package dev.sixik.sdmshop2.libs.platform.utils.repository;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Формат файлов {@link LegacyJsonRepository} должен совпадать с тем, что мод писал до перехода на API SDMAL.
 */
class LegacyJsonRepositoryTest {

    @TempDir
    Path tempDir;

    private record Entity(String id, int value) {
        JsonObject toJson() {
            JsonObject json = new JsonObject();
            json.addProperty("id", id);
            json.addProperty("value", value);
            return json;
        }

        static Entity fromJson(JsonObject json) {
            return new Entity(json.get("id").getAsString(), json.get("value").getAsInt());
        }
    }

    private static RepositoryDefinition<String, Entity> definition() {
        return JsonObjectCodec.definition(s -> s, s -> s, Entity::id, Entity::toJson, Entity::fromJson);
    }

    private Repository<String, Entity> repository() {
        return new LegacyJsonRepositoryManager(tempDir).open("entities", definition());
    }

    @Test
    void writesHumanReadableFilesWithoutEnvelope() throws Exception {
        Repository<String, Entity> repository = repository();
        repository.upsert("sdm:alpha", new Entity("sdm:alpha", 1));
        repository.upsert("other:nested/beta", new Entity("other:nested/beta", 2));
        repository.upsert("plain", new Entity("plain", 3));

        Path dir = tempDir.resolve("entities");
        Path alpha = dir.resolve("alpha.json");
        assertTrue(Files.isRegularFile(alpha), "namespace sdm опускается");
        assertTrue(Files.isRegularFile(dir.resolve("other/nested/beta.json")));
        assertTrue(Files.isRegularFile(dir.resolve("plain.json")));

        String text = Files.readString(alpha);
        assertTrue(text.contains("\n"), "JSON с отступами");
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        assertEquals("sdm:alpha", json.get("id").getAsString());
        assertFalse(json.has("key"), "без обёртки SDMAL");

        try (Stream<Path> files = Files.walk(dir)) {
            assertTrue(files.noneMatch(p -> p.toString().endsWith(".tmp")));
        }
    }

    @Test
    void readsExistingAndLegacyFiles() throws Exception {
        Path dir = Files.createDirectories(tempDir.resolve("entities"));
        Files.writeString(dir.resolve("existing.json"), "{\"id\":\"sdm:existing\",\"value\":5}");
        Files.createDirectories(dir.resolve("sdm"));
        Files.writeString(dir.resolve("sdm/old.json"), "{\"id\":\"sdm:old\",\"value\":6}");
        Files.writeString(dir.resolve("broken.json"), "{not json");

        Repository<String, Entity> repository = repository();
        assertEquals(new Entity("sdm:existing", 5), repository.find("sdm:existing").orElse(null));
        assertEquals(new Entity("sdm:old", 6), repository.find("sdm:old").orElse(null), "старый путь sdm/<path>.json");
        assertTrue(repository.find("sdm:missing").isEmpty());

        Map<String, Entity> all = repository.findAll();
        assertEquals(2, all.size(), "битый файл пропускается");

        assertTrue(repository.delete("sdm:old"));
        assertFalse(Files.exists(dir.resolve("sdm/old.json")));
        assertFalse(repository.delete("sdm:old"));
    }

    @Test
    void concurrentWritesOfSameKeyLeaveValidFile() throws Exception {
        Repository<String, Entity> repository = repository();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                int value = i;
                futures.add(executor.submit(() -> repository.upsert("sdm:race", new Entity("sdm:race", value))));
            }
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertTrue(repository.find("sdm:race").isPresent());
        try (Stream<Path> files = Files.list(tempDir.resolve("entities"))) {
            assertTrue(files.noneMatch(p -> p.toString().endsWith(".tmp")), "временные файлы не остаются");
        }
    }

    @Test
    void customLocationIsUsedOnlyForJsonManager() {
        LegacyJsonRepositoryManager manager = new LegacyJsonRepositoryManager(tempDir.resolve("root"));
        Repository<String, Entity> repository = ModRepositories.open(manager, tempDir.resolve("custom"), "ignored", definition());
        repository.upsert("x", new Entity("x", 1));

        assertTrue(Files.isRegularFile(tempDir.resolve("custom/x.json")));
        assertTrue(ModRepositories.isFileBacked(repository));
    }
}
