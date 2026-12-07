package dev.sixik.sdmshop2.libs.platform.utils.repository;

import dev.sixik.sdmal.api.repository.ChangeAwareRepository;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryChange;
import dev.sixik.sdmal.api.repository.RepositorySubscription;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Кэш в памяти над {@link Repository} SDMAL с асинхронной записью.
 *
 * <p>{@code dev.sixik.sdmal.api.repository.RepositoryStorage} выполняет запись в бэкенд синхронно и под тем же
 * локом, что и чтение кэша: игровой поток ждал бы каждое сохранение (для MongoDB — сетевой запрос). Здесь
 * кэш обновляется сразу, а запись/удаление уходят в {@code ioExecutor}; лок держится только на время
 * работы с картой. Также есть {@link #getOrCreate}, {@link #update} и ленивая подгрузка в
 * {@link #getValue}, на которые рассчитан код магазина и экономики.</p>
 *
 * <p>Если {@code observeRemoteChanges} и бэкенд — {@link ChangeAwareRepository}, изменения с других серверов
 * (MongoDB change stream) перечитывают ключ, а удаления убирают его из кэша.</p>
 */
public final class AsyncRepositoryStorage<K, V> {

    private static final Logger LOGGER = LoggerFactory.getLogger(AsyncRepositoryStorage.class);

    private final Repository<K, V> repository;
    private final Supplier<Map<K, V>> mapFactory;
    private final ExecutorService ioExecutor;
    private final RepositorySubscription subscription;

    private final Object writeLock = new Object();

    private volatile Map<K, V> storage;

    public AsyncRepositoryStorage(Repository<K, V> repository, Supplier<Map<K, V>> createMap, ExecutorService ioExecutor) {
        this(repository, createMap, ioExecutor, true);
    }

    /**
     * @param repository           бэкенд
     * @param createMap            фабрика карты кэша
     * @param ioExecutor           исполнитель записи
     * @param observeRemoteChanges подписаться на удалённые изменения, если бэкенд их поддерживает
     */
    @SuppressWarnings("unchecked")
    public AsyncRepositoryStorage(Repository<K, V> repository, Supplier<Map<K, V>> createMap, ExecutorService ioExecutor,
                                  boolean observeRemoteChanges) {
        this.repository = repository;
        this.mapFactory = createMap;
        this.storage = createMap.get();
        this.ioExecutor = ioExecutor;
        this.subscription = observeRemoteChanges && repository instanceof ChangeAwareRepository<?, ?> changeAware
                ? ((ChangeAwareRepository<K, V>) changeAware).subscribe(this::onRemoteChange)
                : () -> {
        };
    }

    /**
     * @return бэкенд кэша
     */
    public Repository<K, V> repository() {
        return repository;
    }

    private void onRemoteChange(RepositoryChange<K> change) {
        if (change.kind() == RepositoryChange.Kind.DELETE) {
            removeLocalCache(change.key());
        } else {
            reloadFromRemote(change.key());
        }
    }

    public void load(K key) {
        final V value = repository.find(key).orElse(null);
        if (value == null) return;

        synchronized (writeLock) {
            storage.put(key, value);
        }
    }

    /**
     * Полностью перечитывает кэш и подменяет карту после загрузки.
     */
    public void loadAll() {
        Map<K, V> newMap = mapFactory.get();
        newMap.putAll(repository.findAll());

        synchronized (writeLock) {
            this.storage = newMap;
        }
    }

    /**
     * Сразу обновляет кэш и асинхронно сохраняет значение.
     */
    public void putValue(K key, V value) {
        putValue(key, value, true);
    }

    public void putValue(K key, V value, boolean persist) {
        synchronized (writeLock) {
            storage.put(key, value);
        }

        if (persist) {
            saveAsync(key, value, "Failed to async save value for key: {}");
        }
    }

    public void putLocalValue(K key, V value) {
        putValue(key, value, false);
    }

    /**
     * Асинхронно сохраняет закэшированное значение ключа.
     */
    public void update(K key) {
        final V value;
        synchronized (writeLock) {
            value = storage.get(key);
        }

        if (value != null) {
            saveAsync(key, value, "Failed to async update value for key: {}");
        }
    }

    /**
     * Перечитывает ключ из бэкенда (вызывается удалённой синхронизацией).
     */
    public void reloadFromRemote(K key) {
        V updatedValue = repository.find(key).orElse(null);

        synchronized (writeLock) {
            if (updatedValue != null) {
                storage.put(key, updatedValue);
            } else {
                storage.remove(key);
            }
        }
    }

    public void removeLocalCache(K key) {
        synchronized (writeLock) {
            storage.remove(key);
        }
    }

    /**
     * Возвращает значение только из кэша, без обращения к хранилищу.
     */
    @Nullable
    public V getCachedValue(K key) {
        synchronized (writeLock) {
            return storage.get(key);
        }
    }

    /**
     * Значение из кэша, при промахе — из бэкенда (с кэшированием).
     */
    @Nullable
    public V getValue(K key) {
        synchronized (writeLock) {
            final V cached = storage.get(key);
            if (cached != null) {
                return cached;
            }
        }

        final V loaded = repository.find(key).orElse(null);
        if (loaded == null) {
            return null;
        }

        synchronized (writeLock) {
            final V cached = storage.get(key);
            if (cached != null) {
                return cached;
            }

            storage.put(key, loaded);
            return loaded;
        }
    }

    public V getOrCreate(K key, Function<K, V> entityFactory) {
        final V cached = getValue(key);
        if (cached != null) {
            return cached;
        }

        final V newEntity = entityFactory.apply(key);
        synchronized (writeLock) {
            final V existing = storage.get(key);
            if (existing != null) {
                return existing;
            }
            storage.put(key, newEntity);
        }

        saveAsync(key, newEntity, "Failed to async save new entity for key: {}");
        return newEntity;
    }

    public Collection<V> getAllValues() {
        synchronized (writeLock) {
            return new ArrayList<>(storage.values());
        }
    }

    public Collection<K> getAllKeys() {
        synchronized (writeLock) {
            return new ArrayList<>(storage.keySet());
        }
    }

    public Map<K, V> getMap() {
        synchronized (writeLock) {
            return new Object2ObjectOpenHashMap<>(storage);
        }
    }

    /**
     * Сразу убирает значение из кэша и асинхронно удаляет его из бэкенда; при ошибке значение возвращается.
     */
    public void delete(K key) {
        final V oldData;
        synchronized (writeLock) {
            oldData = storage.remove(key);
        }

        ioExecutor.submit(() -> {
            try {
                repository.delete(key);
            } catch (Exception e) {
                LOGGER.error("Failed to async delete value for key: {}", key, e);

                if (oldData != null) {
                    synchronized (writeLock) {
                        storage.put(key, oldData);
                    }
                }
            }
        });
    }

    public int size() {
        synchronized (writeLock) {
            return storage.size();
        }
    }

    public void forEach(BiConsumer<? super K, ? super V> action) {
        getMap().forEach(action);
    }

    /**
     * Синхронно сохраняет значение, только если ключ уже есть в кэше.
     */
    public void save(K key, V value) {
        synchronized (writeLock) {
            if (!storage.containsKey(key)) {
                return;
            }

            storage.put(key, value);
        }

        try {
            repository.upsert(key, value);
        } catch (Exception e) {
            LOGGER.error("Failed to save value for key: {}", key, e);
        }
    }

    public boolean unload(K key) {
        synchronized (writeLock) {
            return storage.remove(key) != null;
        }
    }

    /**
     * Отписывается от удалённых изменений. Бэкенд не закрывается: им владеет менеджер.
     */
    public void close() {
        subscription.close();
    }

    private void saveAsync(K key, V value, String errorMessage) {
        ioExecutor.submit(() -> {
            try {
                repository.upsert(key, value);
            } catch (Exception e) {
                LOGGER.error(errorMessage, key, e);
            }
        });
    }
}
