package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.CurrencyIcon;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import dev.sixik.sdmshop2.libs.sdmeconomy.config.SDMEconomyDataStorageConfig;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Общие помощники для тестов экономики: загрузка реестров Minecraft и изоляция
 * статического состояния {@link SDMEconomyCurrencyRegistry} / {@link SDMEconomyPlatform},
 * которое разделяется со всеми остальными тестами в одной JVM.
 */
public final class EconomyTestSupport {

    private EconomyTestSupport() {
    }

    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        dev.sixik.sdmshop2.TestRegistries.bindItemComponents();
    }


    /**
     * Подменяет статические пути и конфиг {@link SDMEconomyPlatform}.
     *
     * <p>Настоящий {@code SDMEconomyConfigHolder} в тестах не загружается: библиотеки yamlconfig
     * нет на тестовом classpath, а сам холдер пишет config/ в рабочую папку. Остальные статические
     * методы платформы (broadcastCurrencies, syncPlayerAccount) превращаются в no-op.</p>
     */
    public static MockedStatic<SDMEconomyPlatform> mockPlatform(Path currenciesDir, Path playersDataDir) {
        MockedStatic<SDMEconomyPlatform> platform = Mockito.mockStatic(SDMEconomyPlatform.class);
        platform.when(SDMEconomyPlatform::getCurrenciesDir).thenReturn(currenciesDir);
        platform.when(SDMEconomyPlatform::getPlayersDataDir).thenReturn(playersDataDir);
        platform.when(SDMEconomyPlatform::getDataStorageConfig).thenReturn(new SDMEconomyDataStorageConfig());
        return platform;
    }

    public static ResourceLocation id(String path) {
        return Ids.of("sdm_test", path);
    }

    /**
     * Снимок статического состояния реестра валют и путей платформы.
     */
    public static final class RegistrySnapshot {
        private final Map<String, Map<Object, Object>> maps = new HashMap<>();
        private final Object repository;
        private final Object configDir;
        private final Object currenciesDir;
        private final Object playersDir;

        private RegistrySnapshot() {
            for (String name : new String[]{"CURRENCIES", "STORED_CURRENCIES", "CUSTOM_STORED_CURRENCIES",
                    "TYPES", "TYPES_BY_CLASS", "TYPE_IDS_BY_CLASS"}) {
                maps.put(name, new HashMap<>(registryMap(name)));
            }
            repository = get(SDMEconomyCurrencyRegistry.class, "repository");
            configDir = get(SDMEconomyPlatform.class, "CONFIG_DIR");
            currenciesDir = get(SDMEconomyPlatform.class, "CURRENCIES_DIR");
            playersDir = get(SDMEconomyPlatform.class, "PLAYERS_DATA_DIR");
        }

        public void restore() {
            maps.forEach((name, content) -> {
                Map<Object, Object> live = registryMap(name);
                live.clear();
                live.putAll(content);
            });
            set(SDMEconomyCurrencyRegistry.class, "repository", repository);
            set(SDMEconomyPlatform.class, "CONFIG_DIR", configDir);
            set(SDMEconomyPlatform.class, "CURRENCIES_DIR", currenciesDir);
            set(SDMEconomyPlatform.class, "PLAYERS_DATA_DIR", playersDir);
        }
    }

    public static RegistrySnapshot snapshot() {
        return new RegistrySnapshot();
    }

    /**
     * Очищает пользовательские валюты и направляет файлы валют во временную папку.
     */
    public static Path isolateCurrencies(Path tempDir) {
        SDMEconomyCurrencyRegistry.shutdownRepository();
        registryMap("CURRENCIES").clear();
        registryMap("CUSTOM_STORED_CURRENCIES").clear();
        SDMEconomyPlatform.loadConfigDir(tempDir);
        SDMEconomyCurrencyRegistry.registerStoredCurrency(BasicCoinCurrency.CURRENCY);
        return SDMEconomyPlatform.getCurrenciesDir();
    }

    @SuppressWarnings("unchecked")
    public static Map<Object, Object> registryMap(String name) {
        return (Map<Object, Object>) get(SDMEconomyCurrencyRegistry.class, name);
    }

    private static Object get(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Class<?> owner, String name, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Хранимая валюта с настраиваемым стартовым балансом.
     */
    public record TestStoredCurrency(ResourceLocation id, BigDecimal defaultBalance) implements IStoredCurrency {

        public TestStoredCurrency(String path) {
            this(EconomyTestSupport.id(path), BigDecimal.ZERO);
        }

        @Override
        public BigDecimal getDefaultBalance() {
            return defaultBalance;
        }

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public Component getDisplayName() {
            return Component.literal("Test " + id.getPath());
        }

        @Override
        public String format(BigDecimal decimal) {
            return decimal.toPlainString();
        }

        @Override
        public int getColor() {
            return 0;
        }

        @Override
        public CurrencyIcon getIcon() {
            return new CurrencyIcon(IconType.TEXT, "T");
        }
    }
}
