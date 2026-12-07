package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import dev.sixik.sdmshop2.libs.platform.PlatformNetwork;
import dev.sixik.sdmshop2.libs.platform.SDMPlatform;
import dev.sixik.sdmshop2.libs.platform.ServerOperation;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmshop2.libs.platform.utils.repository.ModRepositories;
import dev.sixik.sdmshop2.libs.sdmeconomy.config.SDMEconomyConfigHolder;
import dev.sixik.sdmshop2.libs.sdmeconomy.config.SDMEconomyDataStorageConfig;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.network.SDMEconomyNetwork;
import dev.sixik.sdmshop2.libs.sdmeconomy.network.packets.SendDynamicCurrencyS2C;
import dev.sixik.sdmshop2.libs.sdmeconomy.network.packets.SendPlayerAccountS2C;
import dev.sixik.sdmshop2.utils.exceptions.NotInitializedException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class SDMEconomyPlatform {

    @Nullable
    public static MinecraftServer server;

    public static final String MODID = "sdmeconomy";

    private static Path CONFIG_DIR;
    private static Path CURRENCIES_DIR;
    private static Path PLAYERS_DATA_DIR;
    private static final AtomicBoolean SHUTDOWN_HOOK_REGISTERED = new AtomicBoolean();

    private static RepositoryManager instance;

    public static RepositoryManager getRepositoryManager(MinecraftServer server) {
        if (instance == null) {
            final var config = SDMEconomyPlatform.getDataStorageConfig();
            instance = ModRepositories.createManager(
                    config.storageType,
                    SDMPlatform.resolveSdmDir(PlatformHooks.get().configDir(), "economy"),
                    config.mongodb.uri, config.mongodb.database, config.mongodb.serverName,
                    "sdm_economy"
            );
        }

        return instance;
    }

    public static void loadConfigDir(Path path) {
        CONFIG_DIR = SDMPlatform.resolveSdmDir(path, "economy");
        CURRENCIES_DIR = SDMPlatform.resolveSdmDir(path, "economy/currencies");
    }

    public static void loadPlayersDataDir(Path path) {
        PLAYERS_DATA_DIR = SDMPlatform.resolveSdmDir(path, "economy/players");
    }

    public static Path getConfigDir() {
        if (CONFIG_DIR == null)
            throw new NotInitializedException("CONFIG_DIR");

        return CONFIG_DIR;
    }

    public static Path getPlayersDataDir() {
        if (PLAYERS_DATA_DIR == null)
            throw new NotInitializedException("PLAYERS_DATA_DIR");

        return PLAYERS_DATA_DIR;
    }

    public static Path getCurrenciesDir() {
        if (CURRENCIES_DIR == null)
            throw new NotInitializedException("CURRENCIES_DIR");

        return CURRENCIES_DIR;
    }

    public static void init() {
        SDMEconomyConfigHolder.getConfigRaw();

        SDMPlatform.addOperation(new ServerOperation() {
            @Override
            public void onServerStart(MinecraftServer server) {
                SDMEconomyPlatform.onServerStart(server);
            }

            @Override
            public void onServerStop(MinecraftServer server) {
                SDMEconomyPlatform.onServerStop(server);
            }

            @Override
            public void onReload() {
                SDMEconomyPlatform.onReload();
            }
        });

        SDMEconomyPlatform.loadConfigDir(PlatformHooks.get().configDir());
        SDMEconomyCurrencyRegistry.registerStoredCurrency(BasicCoinCurrency.CURRENCY);
        SDMEconomyCurrencyRegistry.registerType(ResourceLocation.tryBuild("minecraft", "item"), ExternalItemCurrency.TYPE);
        shutdownHook();

        SDMEconomyNetwork.init();
        PlatformEvents.onPlayerJoin(SDMEconomyPlatform::onPlayerJoin);
        PlatformEvents.onPlayerQuit(SDMEconomyPlatform::onPlayerLeft);

        SDMEconomyIntegrations.init();
    }

    public static SDMEconomyDataStorageConfig getDataStorageConfig() {
        return SDMEconomyConfigHolder.getConfig();
    }

    public static void onServerStart(MinecraftServer server) {
        SDMEconomyPlatform.server = server;
        loadPlayersDataDir(server.getWorldPath(LevelResource.ROOT));
        RepositoryManager repositoryManager = getRepositoryManager(server);
        SDMEconomyCurrencyRegistry.initRepository(repositoryManager);
        SDMEconomyService.init(server, repositoryManager);
    }

    public static void onServerStop(MinecraftServer server) {
        SDMEconomyService service = SDMEconomyService.getInstance();
        if (service != null) {
            service.shutdown();
        }
        SDMEconomyCurrencyRegistry.shutdownRepository();
        instance = null;
        SDMEconomyPlatform.server = null;
    }

    public static void onPlayerLeft(ServerPlayer player) {
        SDMEconomyService service = SDMEconomyService.getInstance();
        if (service != null) {
            service.unloadPlayer(player.getUUID());
        }
    }

    public static void shutdownHook() {
        if (!SHUTDOWN_HOOK_REGISTERED.compareAndSet(false, true)) {
            return;
        }

        final Thread thread = new Thread(() -> {
            SDMEconomyService service = SDMEconomyService.getInstance();
            if (service != null) {
                service.shutdown();
            }
            SDMEconomyCurrencyRegistry.shutdownRepository();
            instance = null;
            SDMEconomyPlatform.server = null;
        });
        thread.setDaemon(true);
        Runtime.getRuntime().addShutdownHook(thread);
    }

    public static void onReload() {
        SDMEconomyConfigHolder.reloadConfig();
        SDMEconomyCurrencyRegistry.reload();
        broadcastCurrencies();
    }

    public static void broadcastCurrencies() {
        final MinecraftServer current = server;
        if (current == null) return;

        // Вызов может прийти из потока MongoDB change stream: список игроков читаем только в серверном потоке.
        if (!current.isSameThread()) {
            current.execute(SDMEconomyPlatform::broadcastCurrencies);
            return;
        }

        final CompoundTag nbt = SDMEconomyCurrencyRegistry.serializeCurrencies();
        final SendDynamicCurrencyS2C packet = SendDynamicCurrencyS2C.of(nbt);

        PlatformNetwork.trySend(packet, current.getPlayerList().getPlayers());
    }

    public static void onPlayerJoin(ServerPlayer player) {
        // У игрока может не быть мода (на Fabric ванильный клиент может зайти на сервер).
        if (!PlatformNetwork.trySend(SendDynamicCurrencyS2C.current(), player)) return;
        PlatformNetwork.trySend(SendPlayerAccountS2C.of(player), player);
    }

    /**
     * Отправляет игроку актуальный аккаунт, если он онлайн. Безопасно вызывать из любого потока.
     */
    public static void syncPlayerAccount(UUID gameProfileId) {
        final MinecraftServer current = server;
        if (current == null || gameProfileId == null) {
            return;
        }

        current.execute(() -> syncPlayerAccount(current.getPlayerList().getPlayer(gameProfileId)));
    }

    public static void syncPlayerAccount(ServerPlayer player) {
        if (player == null) {
            return;
        }

        PlatformNetwork.trySend(SendPlayerAccountS2C.of(player), player);
    }
}
