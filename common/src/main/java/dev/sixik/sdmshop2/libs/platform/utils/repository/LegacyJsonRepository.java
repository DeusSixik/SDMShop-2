package dev.sixik.sdmshop2.libs.platform.utils.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Файловый {@link Repository} SDMAL в формате, который мод использовал всегда.
 *
 * <p>Встроенный JSON-бэкенд SDMAL ({@code Repositories.json}) хранит записи как {@code <sha256(key)>.json}
 * с обёрткой {@code {"key":..,"value":..}}, поэтому уже сохранённые магазины, валюты, аккаунты и лимиты
 * он прочитать не может, а редактировать их вручную становится невозможно. Здесь сохраняется прежняя
 * раскладка:</p>
 * <ul>
 *     <li>файл {@code <path>.json} для ключа {@code sdm:<path>} и {@code <namespace>/<path>.json} для
 *     остальных; ключ без namespace — как есть (слэши дают вложенные папки);</li>
 *     <li>чтение по старому пути {@code sdm/<path>.json}, если нового файла нет;</li>
 *     <li>JSON сущности с отступами, без обёртки; {@link #findAll()} обходит папку рекурсивно и пропускает
 *     битые файлы, а не падает целиком.</li>
 * </ul>
 *
 * @param <K> тип ключа
 * @param <V> тип значения
 */
public class LegacyJsonRepository<K, V> implements Repository<K, V> {

    private static final Logger LOGGER = LoggerFactory.getLogger(LegacyJsonRepository.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Блокировки записи по хешу пути. Одну сущность сохраняют и поток сервера (выгрузка игрока), и
     * {@code ioExecutor} (асинхронное сохранение после изменения), а временный файл у них общий:
     * без блокировки один поток переносит чужой {@code .tmp}, второй падает на переносе, а на диске
     * может остаться более старое состояние. Под блокировкой второй писатель сериализует уже
     * актуальную сущность. Блокировки общие для всех экземпляров: одну папку могут открыть несколько
     * репозиториев.
     */
    private static final Object[] WRITE_LOCKS = new Object[64];

    static {
        for (int i = 0; i < WRITE_LOCKS.length; i++) {
            WRITE_LOCKS[i] = new Object();
        }
    }

    private final Path collectionDirectory;
    private final RepositoryDefinition<K, V> definition;

    public LegacyJsonRepository(Path collectionDirectory, RepositoryDefinition<K, V> definition) {
        this.collectionDirectory = collectionDirectory;
        this.definition = definition;

        try {
            if (!Files.exists(this.collectionDirectory)) {
                Files.createDirectories(this.collectionDirectory);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to create collection directory: {}", collectionDirectory, e);
        }
    }

    /**
     * @return папка коллекции
     */
    public Path directory() {
        return collectionDirectory;
    }

    private String rawKey(K id) {
        return definition.keyEncoder().apply(id);
    }

    private Path getFilePath(K id) {
        return collectionDirectory.resolve(toStoragePath(rawKey(id)) + ".json");
    }

    private Path getLegacyFilePath(K id) {
        return collectionDirectory.resolve(toNamespacedStoragePath(rawKey(id)) + ".json");
    }

    private static String toStoragePath(String rawKey) {
        final String normalized = rawKey == null ? "null" : rawKey.replace('\\', '/');
        final int namespaceSeparator = normalized.indexOf(':');
        final String path = namespaceSeparator >= 0
                ? defaultNamespaceStoragePath(normalized, namespaceSeparator)
                : normalized;
        return sanitizeStoragePath(path);
    }

    private static String defaultNamespaceStoragePath(String normalized, int namespaceSeparator) {
        String namespace = normalized.substring(0, namespaceSeparator);
        String path = normalized.substring(namespaceSeparator + 1);
        return "sdm".equals(namespace) ? path : namespace + "/" + path;
    }

    private static String toNamespacedStoragePath(String rawKey) {
        final String normalized = rawKey == null ? "null" : rawKey.replace('\\', '/');
        final int namespaceSeparator = normalized.indexOf(':');
        final String path = namespaceSeparator >= 0
                ? normalized.substring(0, namespaceSeparator) + "/" + normalized.substring(namespaceSeparator + 1)
                : normalized;
        return sanitizeStoragePath(path);
    }

    private static String sanitizeStoragePath(String path) {
        final String[] segments = path.split("/");
        final StringBuilder builder = new StringBuilder();

        for (String segment : segments) {
            if (segment == null || segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                segment = "_";
            }

            segment = segment.replaceAll("[<>:\\\"|?*]", "_");

            if (!builder.isEmpty()) {
                builder.append('/');
            }
            builder.append(segment);
        }

        return builder.isEmpty() ? "_" : builder.toString();
    }

    /**
     * Ошибки записи логируются и не пробрасываются (как и раньше): сохранение идёт из фоновых задач.
     */
    @Override
    public void upsert(K id, V entity) {
        Path path = getFilePath(id);
        final Path tmpPath = path.resolveSibling(path.getFileName() + ".tmp");
        synchronized (WRITE_LOCKS[Math.floorMod(path.toAbsolutePath().normalize().hashCode(), WRITE_LOCKS.length)]) {
            try {
                if (path.getParent() != null && !Files.exists(path.getParent())) {
                    Files.createDirectories(path.getParent());
                }

                try (Writer writer = Files.newBufferedWriter(tmpPath)) {
                    GSON.toJson(JsonObjectCodec.toJsonObject(definition.codec(), entity), writer);
                }
                try {
                    Files.move(tmpPath, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(tmpPath, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to save entity to JSON: {}", path, e);
                try {
                    Files.deleteIfExists(tmpPath);
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Override
    public Optional<V> find(K id) {
        Path path = getFilePath(id);

        if (!Files.isRegularFile(path)) {
            path = getLegacyFilePath(id);
            if (!Files.isRegularFile(path)) {
                return Optional.empty();
            }
        }

        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            return Optional.ofNullable(JsonObjectCodec.fromJsonObject(definition.codec(), json));
        } catch (Exception e) {
            LOGGER.error("Failed to load entity from JSON: {}", path, e);
            return Optional.empty();
        }
    }

    @Override
    public Map<K, V> findAll() {
        Map<K, V> map = new ConcurrentHashMap<>();
        if (!Files.isDirectory(collectionDirectory)) {
            return map;
        }

        try (Stream<Path> paths = Files.walk(collectionDirectory)) {
            paths.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".json"))
                    .sorted(Comparator
                            .comparingInt((Path p) -> collectionDirectory.relativize(p).getNameCount())
                            .reversed()
                            .thenComparing(Path::toString))
                    .forEach(path -> {
                        try (Reader reader = Files.newBufferedReader(path)) {
                            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                            V entity = JsonObjectCodec.fromJsonObject(definition.codec(), json);

                            if (entity != null) {
                                map.put(definition.keyExtractor().apply(entity), entity);
                            }
                        } catch (Exception e) {
                            LOGGER.error("Failed to parse file: {}", path, e);
                        }
                    });
        } catch (Exception e) {
            LOGGER.error("Failed to walk directory: {}", collectionDirectory, e);
        }
        return map;
    }

    @Override
    public boolean delete(K id) {
        try {
            boolean removed = Files.deleteIfExists(getFilePath(id));
            removed |= Files.deleteIfExists(getLegacyFilePath(id));
            return removed;
        } catch (IOException e) {
            LOGGER.error("Failed to delete file for entity: {}", id, e);
            return false;
        }
    }
}
