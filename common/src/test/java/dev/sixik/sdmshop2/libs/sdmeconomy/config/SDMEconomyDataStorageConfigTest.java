package dev.sixik.sdmshop2.libs.sdmeconomy.config;

import dev.sixik.sdmshop2.libs.platform.utils.repository.RepositoryType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Значения по умолчанию конфига. {@link SDMEconomyConfigHolder} не тестируется: библиотеки yamlconfig
 * нет на тестовом classpath, а путь к файлу жёстко задан относительно рабочей папки.
 */
class SDMEconomyDataStorageConfigTest {

    @Test
    void defaultsUseJsonStorageAndStandardCollections() {
        SDMEconomyDataStorageConfig config = new SDMEconomyDataStorageConfig();

        assertEquals(RepositoryType.JSON, config.storageType);
        assertNotNull(config.mongodb);
        assertEquals("sdm_economy", config.mongodb.database);
        assertEquals("accounts", config.mongodb.accountsCollection);
        assertEquals("currencies", config.mongodb.currenciesCollection);
        assertFalse(config.mongodb.serverName.isBlank());
        assertTrue(config.mongodb.uri.startsWith("mongodb://"));
    }
}
