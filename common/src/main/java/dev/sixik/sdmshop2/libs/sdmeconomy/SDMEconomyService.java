package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmal.api.repository.ChangeAwareRepository;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryChange;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmal.api.repository.RepositorySubscription;
import dev.sixik.sdmshop2.libs.platform.utils.repository.AsyncRepositoryStorage;
import dev.sixik.sdmshop2.libs.platform.utils.repository.JsonObjectCodec;
import dev.sixik.sdmshop2.libs.platform.utils.repository.ModRepositories;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Класс в которм храняться данные о всех игроках и их балансах. <br> <br>
 * <p>Основной принцип работы такой что если игрока в течении 10 минут не используют он будет выгружен на диск
 * , но если он понадобиться он будет обратно загружен</p>
 */
public class SDMEconomyService {

    public static final Logger LOGGER = LoggerFactory.getLogger(SDMEconomyService.class);

    @Getter
    private static SDMEconomyService Instance;

    public static SDMEconomyService init(MinecraftServer server, RepositoryManager manager) {
        return init(new SDMEconomyService(server, manager));
    }

    public static SDMEconomyService init(SDMEconomyService service) {
        Instance = service;
        return service;
    }

    protected AsyncRepositoryStorage<UUID, BankAccount> accountRepository;
    protected Repository<UUID, BankAccount> accountBackend;
    protected RepositorySubscription remoteAccountSubscription;
    protected final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    protected RepositoryManager repositoryManager;

    @Getter
    private Path dataFolder;

    public SDMEconomyService() {
        this(null, null);
    }

    public SDMEconomyService(MinecraftServer server, RepositoryManager manager) {
        if(manager == null) return;
        this.repositoryManager = manager;
        this.dataFolder = SDMEconomyPlatform.getPlayersDataDir().resolve("accounts");
        try {
            Files.createDirectories(dataFolder);
        } catch (IOException e) {
            throw new RuntimeException("Can't create economy accounts folder: " + dataFolder, e);
        }
        this.accountBackend = ModRepositories.open(
                manager,
                dataFolder,
                SDMEconomyPlatform.getDataStorageConfig().mongodb.accountsCollection,
                JsonObjectCodec.definition(
                        UUID::toString,
                        UUID::fromString,
                        BankAccount::getGameProfileOwnerId,
                        BankAccount::serializeJson,
                        json -> {
                            BankAccount obj = BankAccount.deserializeJson(json);
                            obj.setOnUpdate(() -> accountRepository.update(obj.getGameProfileOwnerId()));
                            return obj;
                        }
                )
        );
        // Кэш не подписываем на удалённые изменения: он подменял бы объект аккаунта в кэше новым,
        // и ссылки, уже полученные игровым кодом, переставали бы сохраняться. Клиенту изменения не отправлялись.
        this.accountRepository = new AsyncRepositoryStorage<>(accountBackend, Object2ObjectOpenHashMap::new, ioExecutor, false);
        if (accountBackend instanceof ChangeAwareRepository<UUID, BankAccount> changeAware) {
            this.remoteAccountSubscription = changeAware.subscribe(this::onRemoteAccountChange);
        }
    }

    private void onRemoteAccountChange(RepositoryChange<UUID> change) {
        if (change.kind() == RepositoryChange.Kind.DELETE) {
            onRemoteAccountDelete(change.key());
        } else {
            onRemoteAccountUpdate(change.key());
        }
    }

    /**
     * Аккаунт изменён другим сервером (MongoDB change stream): обновляем кэшированный объект
     * на месте и синхронизируем баланс с клиентом, если игрок онлайн.
     */
    protected void onRemoteAccountUpdate(UUID gameProfileId) {
        BankAccount cached = accountRepository.getCachedValue(gameProfileId);
        if (cached == null) {
            return; // не в памяти — загрузится из базы при следующем обращении
        }

        BankAccount remote = accountBackend.find(gameProfileId).orElse(null);
        if (remote == null) {
            onRemoteAccountDelete(gameProfileId);
            return;
        }

        cached.replaceBalancesFrom(remote);
        SDMEconomyPlatform.syncPlayerAccount(gameProfileId);
    }

    /**
     * Аккаунт удалён в базе другим сервером: обнуляем балансы кэшированного объекта.
     */
    protected void onRemoteAccountDelete(UUID gameProfileId) {
        BankAccount cached = accountRepository.getCachedValue(gameProfileId);
        if (cached == null) {
            return;
        }

        cached.replaceBalancesFrom(new BankAccount(gameProfileId));
        SDMEconomyPlatform.syncPlayerAccount(gameProfileId);
    }

    /**
     * Получает данные игрока с его валютами. <br>
     * <p>Если игрока нет в кэше он будет загружен с диска</p>
     * @param gameProfileId {@link com.mojang.authlib.GameProfile}
     */
    public BankAccount getAccount(UUID gameProfileId) {
        return accountRepository.getOrCreate(gameProfileId, (player) -> {
            BankAccount account = new BankAccount(player);
            account.setOnUpdate(() -> accountRepository.update(account.getGameProfileOwnerId()));
            return account;
        });
    }

    /**
     * Выгружает игрока из памяти на диск если он уже не нужно
     * @param gameProfileId {@link com.mojang.authlib.GameProfile}
     */
    public void unloadPlayer(UUID gameProfileId) {
        BankAccount account = accountRepository.getValue(gameProfileId);
        if (account != null && account.isDirty()) {
            accountRepository.save(gameProfileId, account);
            account.markClean();
        }

        accountRepository.unload(gameProfileId);
    }

    /**
     * Сохраняет все Аккаунты нуждающиеся в этом
     */
    public void saveAllDirty() {
        ioExecutor.submit(() -> {
            saveAllDirtyNow();
        });
    }

    public void saveAllDirtyNow() {
        if (accountRepository == null) return;

        for (BankAccount acc : accountRepository.getAllValues()) {
            if (acc.isDirty()) {
                accountRepository.save(acc.getGameProfileOwnerId(), acc);
                acc.markClean();
            }
        }
    }

    public void shutdown() {
        saveAllDirtyNow();
        ioExecutor.shutdown();
        try {
            if (!ioExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                ioExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            ioExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        if (remoteAccountSubscription != null) {
            remoteAccountSubscription.close();
            remoteAccountSubscription = null;
        }

        if (repositoryManager != null) {
            repositoryManager.close();
            repositoryManager = null;
        }

        if (Instance == this) {
            Instance = null;
        }
    }

}
