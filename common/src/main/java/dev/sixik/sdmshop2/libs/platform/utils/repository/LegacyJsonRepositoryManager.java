package dev.sixik.sdmshop2.libs.platform.utils.repository;

import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import dev.sixik.sdmal.api.repository.RepositoryManager;

import java.nio.file.Path;
import java.util.Objects;

/**
 * {@link RepositoryManager} SDMAL над {@link LegacyJsonRepository} (прежний формат файлов мода).
 *
 * <p>{@link #open(String, RepositoryDefinition)} кладёт коллекцию в {@code root/<name>}; данные, которые
 * мод держит не в корне (аккаунты в папке мира, валюты, лимиты), открываются через
 * {@link #openAt(Path, RepositoryDefinition)} — см. {@link ModRepositories#open}.</p>
 *
 * <p>{@link #close()} ничего не делает: ресурсов нет, а экземпляр переиспользуется между перезапусками
 * встроенного сервера.</p>
 */
public final class LegacyJsonRepositoryManager implements RepositoryManager {

    private final Path defaultRoot;

    public LegacyJsonRepositoryManager(Path defaultRoot) {
        this.defaultRoot = Objects.requireNonNull(defaultRoot, "defaultRoot");
    }

    /**
     * @return корень коллекций по умолчанию
     */
    public Path root() {
        return defaultRoot;
    }

    @Override
    public <K, V> Repository<K, V> open(String name, RepositoryDefinition<K, V> definition) {
        Objects.requireNonNull(name, "name");
        return openAt(defaultRoot.resolve(name), definition);
    }

    /**
     * @param directory  папка коллекции
     * @param definition ключи и кодек
     * @return репозиторий в указанной папке
     */
    public <K, V> Repository<K, V> openAt(Path directory, RepositoryDefinition<K, V> definition) {
        return new LegacyJsonRepository<>(Objects.requireNonNull(directory, "directory"),
                Objects.requireNonNull(definition, "definition"));
    }

    @Override
    public void close() {
    }
}
