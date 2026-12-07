package dev.sixik.sdmshop2.libs.platform.utils.repository;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCommandException;
import com.mongodb.ServerApi;
import com.mongodb.ServerApiVersion;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import com.mongodb.client.model.changestream.FullDocument;
import com.mongodb.client.model.changestream.OperationType;
import dev.sixik.sdmal.api.repository.ChangeAwareRepository;
import dev.sixik.sdmal.api.repository.RepositoryChange;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmal.api.repository.RepositorySubscription;
import org.bson.BsonDocument;
import org.bson.Document;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * {@link RepositoryManager} SDMAL над MongoDB в формате документов, который мод использовал всегда.
 *
 * <p>MongoDB-бэкенд SDMAL ({@code Repositories.mongo}) хранит запись как {@code {_id, payload_json: "<строка>"}};
 * уже существующие коллекции магазинов, аккаунтов, валют и лимитов он прочитать не может. Здесь сохраняется
 * прежний формат: поля сущности в корне документа + {@code _id}, {@code last_updated_by} и
 * {@code _sdm_meta}. Отличия от SDMAL, на которые рассчитан код мода:</p>
 * <ul>
 *     <li>один {@link MongoClient} на URI с подсчётом ссылок — несколько менеджеров (магазин и экономика)
 *     делят соединение;</li>
 *     <li>один поток change stream на базу; события о собственных записях сервера (по {@code serverName})
 *     и эхо собственных удалений подписчикам не доставляются;</li>
 *     <li>без replica set хранилище работает, только без live-синхронизации;</li>
 *     <li>соединение открывается лениво при первом {@link #open} (или явным {@link #init()}); после
 *     {@link #close()} менеджер можно открыть снова.</li>
 * </ul>
 */
public final class LegacyMongoRepositoryManager implements RepositoryManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(LegacyMongoRepositoryManager.class);

    private static final String ID_FIELD = "_id";
    private static final String LEGACY_UPDATED_BY_FIELD = "last_updated_by";
    private static final String META_FIELD = "_sdm_meta";
    private static final String META_UPDATED_BY_FIELD = "updated_by";
    private static final String META_UPDATED_AT_FIELD = "updated_at";
    private static final String META_SCHEMA_VERSION_FIELD = "schema_version";

    private static final Map<String, MongoClient> SHARED_CLIENTS = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> CLIENT_REFERENCES = new ConcurrentHashMap<>();

    private final String connectionString;
    private final String dbName;
    private final String serverIdentifier;

    private final Map<String, List<LegacyMongoRepository<?, ?>>> listeners = new ConcurrentHashMap<>();

    private MongoClient client;
    private MongoDatabase database;
    private Thread watchThread;
    private volatile boolean initialized;

    /**
     * @param uri  строка подключения
     * @param db   имя базы
     * @param name имя сервера для фильтрации собственных изменений; пустое — случайный UUID
     */
    public LegacyMongoRepositoryManager(String uri, String db, String name) {
        this.connectionString = Objects.requireNonNull(uri, "uri");
        this.dbName = Objects.requireNonNull(db, "db");
        this.serverIdentifier = (name == null || name.isEmpty()) ? UUID.randomUUID().toString() : name;
    }

    /**
     * @return имя этого сервера в метаданных документов
     */
    public String getServerIdentifier() {
        return serverIdentifier;
    }

    /**
     * Открывает (или берёт общий) клиент и запускает наблюдение за базой. Повторный вызов ничего не делает.
     */
    public synchronized void init() {
        if (initialized) {
            return;
        }

        this.client = SHARED_CLIENTS.computeIfAbsent(connectionString, uri -> {
            LOGGER.info("Creating new MongoDB Client for URI: {}", uri);
            ServerApi serverApi = ServerApi.builder().version(ServerApiVersion.V1).build();
            MongoClientSettings settings = MongoClientSettings.builder()
                    .applyConnectionString(new ConnectionString(uri))
                    .serverApi(serverApi)
                    .build();
            return MongoClients.create(settings);
        });

        CLIENT_REFERENCES.computeIfAbsent(connectionString, k -> new AtomicInteger(0)).incrementAndGet();
        this.database = client.getDatabase(dbName);
        initialized = true;
        startWatchingDatabase();
    }

    @Override
    public synchronized <K, V> ChangeAwareRepository<K, V> open(String name, RepositoryDefinition<K, V> definition) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(definition, "definition");
        init();

        LegacyMongoRepository<K, V> repository =
                new LegacyMongoRepository<>(database.getCollection(name), serverIdentifier, definition);
        listeners.computeIfAbsent(name, k -> new CopyOnWriteArrayList<>()).add(repository);
        return repository;
    }

    private void startWatchingDatabase() {
        if (watchThread != null && watchThread.isAlive()) {
            return;
        }

        final MongoDatabase watchedDatabase = database;
        watchThread = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try (MongoCursor<ChangeStreamDocument<Document>> cursor = watchedDatabase.watch()
                        .fullDocument(FullDocument.UPDATE_LOOKUP)
                        .cursor()) {

                    LOGGER.info("MongoDB watcher started for database '{}'", dbName);

                    while (cursor.hasNext() && !Thread.currentThread().isInterrupted()) {
                        dispatch(cursor.next());
                    }
                } catch (Exception e) {
                    if (Thread.currentThread().isInterrupted() || e instanceof InterruptedException) {
                        break;
                    }

                    if (isUnsupportedChangeStream(e)) {
                        LOGGER.warn("MongoDB change streams are not available for database '{}'. Repository storage will still work, but remote live-sync is disabled. Use a replica set if you need multi-server sync.", dbName);
                        break;
                    }

                    LOGGER.error("MongoDB watcher disconnected! Retrying in 5 seconds...", e);
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            LOGGER.info("MongoDB watcher thread for '{}' stopped.", dbName);
        }, "SDM-Global-Watcher-" + dbName);

        watchThread.setDaemon(true);
        watchThread.start();
    }

    private void dispatch(ChangeStreamDocument<Document> change) {
        if (change.getNamespace() == null) return;
        List<LegacyMongoRepository<?, ?>> targets = listeners.get(change.getNamespace().getCollectionName());
        if (targets == null || targets.isEmpty()) return;

        BsonDocument documentKey = change.getDocumentKey();
        if (documentKey == null || !documentKey.containsKey(ID_FIELD) || !documentKey.get(ID_FIELD).isString()) return;
        String rawId = documentKey.getString(ID_FIELD).getValue();

        if (isOwnChange(change.getFullDocument())) {
            return;
        }

        OperationType opType = change.getOperationType();
        for (LegacyMongoRepository<?, ?> repository : targets) {
            if (opType == OperationType.INSERT || opType == OperationType.REPLACE || opType == OperationType.UPDATE) {
                repository.onRemoteChange(RepositoryChange.Kind.UPSERT, rawId);
            } else if (opType == OperationType.DELETE) {
                repository.onRemoteChange(RepositoryChange.Kind.DELETE, rawId);
            }
        }
    }

    private boolean isOwnChange(@Nullable Document fullDoc) {
        if (fullDoc == null) {
            return false;
        }

        if (serverIdentifier.equals(fullDoc.getString(LEGACY_UPDATED_BY_FIELD))) {
            return true;
        }

        Object meta = fullDoc.get(META_FIELD);
        if (meta instanceof Document metaDocument) {
            return serverIdentifier.equals(metaDocument.getString(META_UPDATED_BY_FIELD));
        }

        return false;
    }

    private static boolean isUnsupportedChangeStream(Exception e) {
        if (e instanceof MongoCommandException commandException) {
            String codeName = commandException.getErrorCodeName();
            return commandException.getErrorCode() == 40573
                    || "IllegalOperation".equals(codeName)
                    || "CommandNotSupported".equals(codeName);
        }

        return false;
    }

    @Override
    public synchronized void close() {
        if (!initialized) {
            return;
        }

        if (watchThread != null && watchThread.isAlive()) {
            watchThread.interrupt();
        }
        watchThread = null;
        listeners.values().forEach(list -> list.forEach(LegacyMongoRepository::clearSubscribers));
        listeners.clear();
        initialized = false;
        database = null;

        AtomicInteger refs = CLIENT_REFERENCES.get(connectionString);
        if (refs != null && refs.decrementAndGet() <= 0) {
            LOGGER.info("Closing MongoDB Client for URI: {}", connectionString);
            MongoClient sharedClient = SHARED_CLIENTS.remove(connectionString);
            CLIENT_REFERENCES.remove(connectionString);

            if (sharedClient != null) {
                sharedClient.close();
            }
        }
        client = null;
    }

    /**
     * Коллекция MongoDB в прежнем формате документов.
     */
    private static final class LegacyMongoRepository<K, V> implements ChangeAwareRepository<K, V> {

        private final MongoCollection<Document> collection;
        private final String serverIdentifier;
        private final RepositoryDefinition<K, V> definition;
        private final List<Subscriber<K>> subscribers = new CopyOnWriteArrayList<>();
        private final Map<String, Long> localDeletes = new ConcurrentHashMap<>();

        private LegacyMongoRepository(MongoCollection<Document> collection, String serverIdentifier,
                                      RepositoryDefinition<K, V> definition) {
            this.collection = collection;
            this.serverIdentifier = serverIdentifier;
            this.definition = definition;
        }

        private String rawKey(K key) {
            return definition.keyEncoder().apply(key);
        }

        @Override
        public void upsert(K id, V entity) {
            String stringId = rawKey(id);
            JsonObject json = JsonObjectCodec.toJsonObject(definition.codec(), entity);

            Document doc = Document.parse(json.toString());
            doc.put(ID_FIELD, stringId);
            doc.put(LEGACY_UPDATED_BY_FIELD, serverIdentifier);
            doc.put(META_FIELD, new Document()
                    .append(META_UPDATED_BY_FIELD, serverIdentifier)
                    .append(META_UPDATED_AT_FIELD, System.currentTimeMillis())
                    .append(META_SCHEMA_VERSION_FIELD, 1));

            collection.replaceOne(Filters.eq(ID_FIELD, stringId), doc, new ReplaceOptions().upsert(true));
        }

        @Override
        public Optional<V> find(K id) {
            Document doc = collection.find(Filters.eq(ID_FIELD, rawKey(id))).first();
            if (doc == null) return Optional.empty();

            try {
                return Optional.ofNullable(JsonObjectCodec.fromJsonObject(definition.codec(), toEntityJson(doc)));
            } catch (Exception e) {
                LOGGER.error("Failed to deserialize entity from MongoDB. Doc ID: {}", doc.get(ID_FIELD), e);
                return Optional.empty();
            }
        }

        @Override
        public Map<K, V> findAll() {
            Map<K, V> map = new ConcurrentHashMap<>();
            for (Document doc : collection.find()) {
                try {
                    V entity = JsonObjectCodec.fromJsonObject(definition.codec(), toEntityJson(doc));
                    if (entity != null) {
                        map.put(definition.keyExtractor().apply(entity), entity);
                    }
                } catch (Exception e) {
                    LOGGER.error("Failed to deserialize entity from MongoDB. Doc ID: {}", doc.get(ID_FIELD), e);
                }
            }
            return map;
        }

        @Override
        public boolean delete(K id) {
            cleanupLocalDeletes();
            final String stringId = rawKey(id);
            localDeletes.put(stringId, System.currentTimeMillis());
            return collection.deleteOne(Filters.eq(ID_FIELD, stringId)).getDeletedCount() != 0;
        }

        @Override
        public RepositorySubscription subscribe(Consumer<RepositoryChange<K>> listener, Consumer<Throwable> onFailure) {
            Subscriber<K> subscriber = new Subscriber<>(Objects.requireNonNull(listener, "listener"),
                    Objects.requireNonNull(onFailure, "onFailure"));
            subscribers.add(subscriber);
            return () -> subscribers.remove(subscriber);
        }

        private void clearSubscribers() {
            subscribers.clear();
        }

        private void onRemoteChange(RepositoryChange.Kind kind, String rawId) {
            if (kind == RepositoryChange.Kind.DELETE && localDeletes.remove(rawId) != null) {
                return;
            }
            if (subscribers.isEmpty()) {
                return;
            }

            final K key;
            try {
                key = definition.keyDecoder().apply(rawId);
            } catch (Exception e) {
                LOGGER.warn("Ignoring MongoDB change with undecodable id '{}'", rawId, e);
                return;
            }
            if (key == null) return;

            RepositoryChange<K> change = new RepositoryChange<>(kind, key);
            for (Subscriber<K> subscriber : subscribers) {
                try {
                    subscriber.listener().accept(change);
                } catch (Throwable throwable) {
                    subscriber.onFailure().accept(throwable);
                }
            }
        }

        private static JsonObject toEntityJson(Document doc) {
            JsonObject json = JsonParser.parseString(doc.toJson()).getAsJsonObject();
            json.remove(ID_FIELD);
            json.remove(LEGACY_UPDATED_BY_FIELD);
            json.remove(META_FIELD);
            return json;
        }

        private void cleanupLocalDeletes() {
            final long threshold = System.currentTimeMillis() - 60_000L;
            localDeletes.entrySet().removeIf(entry -> entry.getValue() < threshold);
        }

        private record Subscriber<K>(Consumer<RepositoryChange<K>> listener, Consumer<Throwable> onFailure) {
        }
    }
}
