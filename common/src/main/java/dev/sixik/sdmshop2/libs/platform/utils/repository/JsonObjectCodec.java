package dev.sixik.sdmshop2.libs.platform.utils.repository;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmal.api.repository.RepositoryCodec;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;

import java.util.Objects;
import java.util.function.Function;

/**
 * {@link RepositoryCodec} SDMAL, работающий с {@link JsonObject} напрямую.
 *
 * <p>Хранилища мода ({@link LegacyJsonRepository}, {@link LegacyMongoRepositoryManager}) пишут сущность как
 * JSON-объект (файл с отступами или поля документа MongoDB), поэтому для них кодек отдаёт объект без
 * промежуточной строки. Любой другой бэкенд SDMAL видит обычный строковый кодек.</p>
 *
 * @param <V> тип значения
 */
public interface JsonObjectCodec<V> extends RepositoryCodec<V> {

    /**
     * @param value значение
     * @return JSON-представление значения
     */
    JsonObject toJson(V value);

    /**
     * @param json сохранённое представление
     * @return значение или {@code null}, если запись не удалось разобрать
     */
    V fromJson(JsonObject json);

    @Override
    default String encode(V value) {
        return toJson(value).toString();
    }

    @Override
    default V decode(String json) {
        return fromJson(JsonParser.parseString(json).getAsJsonObject());
    }

    /**
     * @param serializer   значение → JSON
     * @param deserializer JSON → значение
     * @return кодек на основе двух функций
     */
    static <V> JsonObjectCodec<V> of(Function<V, JsonObject> serializer, Function<JsonObject, V> deserializer) {
        Objects.requireNonNull(serializer, "serializer");
        Objects.requireNonNull(deserializer, "deserializer");
        return new JsonObjectCodec<>() {
            @Override
            public JsonObject toJson(V value) {
                return serializer.apply(value);
            }

            @Override
            public V fromJson(JsonObject json) {
                return deserializer.apply(json);
            }
        };
    }

    /**
     * Собирает {@link RepositoryDefinition} SDMAL из функций в стиле прежнего {@code RepoDefinition}.
     *
     * @param keyEncoder   ключ → строка
     * @param keyDecoder   строка → ключ (для событий удалённой синхронизации)
     * @param keyExtractor значение → ключ
     * @param serializer   значение → JSON
     * @param deserializer JSON → значение
     * @return определение репозитория
     */
    static <K, V> RepositoryDefinition<K, V> definition(
            Function<K, String> keyEncoder,
            Function<String, K> keyDecoder,
            Function<V, K> keyExtractor,
            Function<V, JsonObject> serializer,
            Function<JsonObject, V> deserializer
    ) {
        return new RepositoryDefinition<>(keyEncoder, keyDecoder, keyExtractor, of(serializer, deserializer));
    }

    /**
     * @return JSON-объект значения для любого кодека SDMAL
     */
    static <V> JsonObject toJsonObject(RepositoryCodec<V> codec, V value) {
        if (codec instanceof JsonObjectCodec<V> jsonCodec) {
            return jsonCodec.toJson(value);
        }
        return JsonParser.parseString(codec.encode(value)).getAsJsonObject();
    }

    /**
     * @return значение из JSON-объекта для любого кодека SDMAL (может быть {@code null})
     */
    static <V> V fromJsonObject(RepositoryCodec<V> codec, JsonObject json) {
        if (codec instanceof JsonObjectCodec<V> jsonCodec) {
            return jsonCodec.fromJson(json);
        }
        return codec.decode(json.toString());
    }
}
