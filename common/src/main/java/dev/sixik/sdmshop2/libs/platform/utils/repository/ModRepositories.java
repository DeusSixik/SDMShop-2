package dev.sixik.sdmshop2.libs.platform.utils.repository;

import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmal.api.repository.RepositoryManagerRegistry;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Выбор и открытие хранилищ мода поверх API репозиториев SDMAL.
 */
public final class ModRepositories {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModRepositories.class);

    /**
     * Фабрики сторонних хранилищ для {@link RepositoryType#CUSTOM}. Модуль регистрирует фабрику
     * один раз при инициализации под id {@code sdm_shop} (магазин) или {@code sdm_economy} (экономика).
     */
    public static final RepositoryManagerRegistry CUSTOM_MANAGERS = new RepositoryManagerRegistry();

    private ModRepositories() {
    }

    /**
     * Создаёт менеджер по типу хранилища из конфига.
     *
     * @param type         тип хранилища
     * @param jsonRoot     корень JSON-коллекций (и запасной вариант для CUSTOM)
     * @param mongoUri     URI MongoDB
     * @param mongoDb      база MongoDB
     * @param mongoServer  имя сервера для синхронизации MongoDB
     * @param customId     id фабрики в {@link #CUSTOM_MANAGERS}
     * @return менеджер хранилища
     */
    public static RepositoryManager createManager(RepositoryType type, Path jsonRoot,
                                                  String mongoUri, String mongoDb, String mongoServer,
                                                  String customId) {
        return switch (type) {
            case JSON -> new LegacyJsonRepositoryManager(jsonRoot);
            case MONGODB -> new LegacyMongoRepositoryManager(mongoUri, mongoDb, mongoServer);
            case CUSTOM -> createOrDefault(customId, () -> new LegacyJsonRepositoryManager(jsonRoot));
        };
    }

    /**
     * @return менеджер из {@link #CUSTOM_MANAGERS} или {@code fallback}, если фабрики с таким id нет
     */
    public static RepositoryManager createOrDefault(String id, Supplier<? extends RepositoryManager> fallback) {
        try {
            return CUSTOM_MANAGERS.create(id);
        } catch (IllegalArgumentException missing) {
            LOGGER.warn("No custom repository manager registered as '{}', falling back to JSON storage", id);
            return fallback.get();
        }
    }

    /**
     * Открывает коллекцию: в JSON-хранилище мода — в папке {@code fileLocation} (если задана), в остальных
     * хранилищах — под именем {@code name} (коллекция MongoDB и т.п.).
     */
    public static <K, V> Repository<K, V> open(RepositoryManager manager, @Nullable Path fileLocation, String name,
                                               RepositoryDefinition<K, V> definition) {
        Objects.requireNonNull(manager, "manager");
        if (fileLocation != null && manager instanceof LegacyJsonRepositoryManager json) {
            return json.openAt(fileLocation, definition);
        }
        return manager.open(name, definition);
    }

    /**
     * @return {@code true}, если репозиторий хранит данные в JSON-файлах мода
     */
    public static boolean isFileBacked(Repository<?, ?> repository) {
        return repository instanceof LegacyJsonRepository<?, ?>;
    }
}
