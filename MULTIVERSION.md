# Мультиверсия: Stonecutter + SDM-Advanced-Library

Ветка `1.20.1-stonecutter-sdmal`. Architectury (API и плагин Architectury Loom) удалён. Его заменили
[SDM-Advanced-Library](https://github.com/DeusSixik/SDM-Advanced-Library) (SDMAL) 1.0.1 и тонкий
платформенный слой внутри мода. Сборка разных версий Minecraft идёт через Stonecutter 0.10.

## Матрица версий

Целевой диапазон был 1.20–26.3. Версии взяты как пересечение поддержки SDMAL 1.0.1 и UniGui 1.7.1:
у остальных версий нет артефактов хотя бы одной из этих библиотек.

| MC | Java | Fabric | Forge | NeoForge | Тесты `common` |
|---|---|---|---|---|---|
| 1.20.1 | 17 | ✅ | ✅ (ModDevGradle legacyforge, reobf + refmap) | — (в 1.20.1 NeoForge = Forge) | 275/275 |
| 1.21.1 | 21 | ✅ | ✅ (ForgeGradle 7) | ✅ (ModDevGradle) | 267/267 * |
| 26.1.2 | 25 | ✅ | ✅ | ✅ | 267/267 * |
| 26.3 | 25 | ✅ | ✅ | ✅ | 267/267 * |

\* 8 тестов интеграции FTB Quests компилируются только там, где FTB Quests есть для Fabric (1.20.1, 1.21.1, 26.1.2).

Почему не собираются другие версии:
- **1.20.2–1.20.6, 1.21.2–1.21.11.** Нет ни SDMAL, ни UniGui.
- **26.2.** UniGui есть, SDMAL 1.0.1 нет.
- **NeoForge 1.20.1.** SDMAL публикует его как neoforge(legacy), но для UniGui 1.7.1 его нет.

## Сборка

```powershell
./gradlew buildAll          # все 11 сочетаний → build/libs/<mod_version>/
./gradlew :common:1.20.1:test
./gradlew :fabric:26.3:build
```

Нужна JDK 25 для запуска Gradle 9.8. Тулчейны 17/21/25 скачиваются через foojay.
`--configure-on-demand` ускоряет сборку одного узла.

Активная версия для IDE задаётся в `stonecutter.gradle` (`stonecutter.active`). Исходники в Git
всегда хранятся в состоянии `vcsVersion = 1.20.1`.

### Игровые тесты (GameTest)

```powershell
./gradlew gameTestAll --continue   # все 11 сочетаний
./gradlew :fabric:26.3:gameTest    # одно сочетание
```

Каждый `gameTest` запускает выделенный тест-сервер с отдельным модом `sdmshop2_gametest`
(source set `gametest`, в JAR не попадает) и падает, если в логе сервера нет
`All N required tests passed`. Код выхода тест-сервера не используется: сервер, упавший на
загрузке модов, может выйти с 0.

- Сами тесты — `common/src/gametest/.../SDMShopGameTests.java`, общие для всех версий: цели
  миксинов (включая клиентские — проверяются по байткоду), события входа/выхода игрока, хук
  перезагрузки ресурсов, запуск сервисов, операции со счётом, сериализация магазина с реестрами
  сервера.
- Регистрация под лоадер — `<loader>/src/gametest`. До 26.1 — генератор `TestFunction`
  (Fabric: точка входа `fabric-gametest`, Forge/NeoForge: `@GameTestHolder`). С 26.1 — функции в
  реестре `test_function` и JSON в `data/sdmshop2_gametest/test_instance/`.
- Задачи запуска: Fabric — `runGametest` (JUnit-отчёт в `build/gametest/report.xml`),
  NeoForge и Forge 1.20.1 — `runGameTestServer`, Forge 1.21.1+ — `runGametestGameTestServer`.
  Логи — `run/gametest*/logs/latest.log` версии.
- Forge 1.21.1+ (ForgeGradle 7): ресурсы source set'а собираются в папку его классов, иначе Forge
  видит `classes` и `resources` как два модуля с одним пакетом и dev-запуск не стартует.

### ⚠ Forge-артефакты SDMAL

На JitPack у SDMAL 1.0.1 **нет Forge-артефактов** ни для одной версии. Сборка Forge там падает в
Minecraft Mavenizer (`assertNotCacheOnly`). Чтобы собрать Forge-версии мода, их нужно один раз
опубликовать локально из исходников SDMAL (тег 1.0.1):

```powershell
./gradlew publishToMavenLocal -PjitpackGroup=com.github.DeusSixik.SDM-Advanced-Library -PjitpackVersion=1.0.1
```

`mavenLocal()` подключён только для этой группы (`build.gradle`). Fabric и NeoForge берутся с JitPack.
Хорошо бы починить JitPack-сборку в самой библиотеке.

### Какой файл распространять

| Лоадер | Файл |
|---|---|
| Fabric | `sdmshop2-fabric-<ver>+<mc>.jar` (библиотеки во `META-INF/jars`) |
| Forge 1.20.1 | `sdmshop2-forge-<ver>+1.20.1.jar` (reobf, jarJar) |
| Forge 1.21.1+ | `sdmshop2-forge-<ver>+<mc>-all.jar` (jarJar; файл без `-all` — без библиотек) |
| NeoForge | `sdmshop2-neoforge-<ver>+<mc>.jar` (jarJar) |

`buildAll` / `buildAndCollect` копирует нужный файл в `build/libs/<mod_version>/`.

## Структура

```
settings.gradle       Stonecutter: ветки common/fabric/forge/neoforge × версии
stonecutter.gradle    константы (лоадер, интеграции), замена ResourceLocation→Identifier для >=1.21.11
build.gradle          общие соглашения для всех узлов (Java, репозитории, ресурсы, сборка common в лоадер)
gradle.properties     версии библиотек, integrations.<mc>[.<loader>]
common/               общий код; компилируется против ванильного MC (Loom), тесты JUnit
fabric|forge|neoforge/  точки входа и платформенный слой; versions/<mc>/gradle.properties
forge/build.legacy.gradle  Forge 1.20.1 (ModDevGradle legacyforge)
```

Лоадер компилирует обработанные Stonecutter исходники `common` вместе со своими: получается один JAR
без отдельного common-мода.

Версионные куски кода оформлены комментариями Stonecutter:

```java
//? if >=1.21.5 {
/*return nbt.getStringOr(key, "");
*///?} else {
return nbt.getString(key);
//?}
```

Различия API Minecraft собраны в хелперах, поэтому основной код от версии не зависит:
`Ids` (ResourceLocation), `ItemStacks` (NBT ↔ data components), `NbtExtern` (getter'ы с Optional),
`McCompat` (права команд, реестры, SNBT, время, I18n, drop, шерсть), `RegistryContext`.

## Таблица соответствия Architectury → SDMAL

| Architectury API | Где использовался | Замена | Статус в SDMAL |
|---|---|---|---|
| `SimpleNetworkManager`, `MessageType`, `BaseS2CMessage` | SDMShopNetwork, SDMEconomyNetwork; SendLimiterDataS2C, SendPlayerAccountS2C, SendDynamicCurrencyS2C | `@NetworkPacket(id, side)` record + `Packet.send(...)`; полезная нагрузка — `byte[]` (NBT) | ✅ есть |
| `NetworkManager.PacketContext` | Async*Tasks, пакеты и запросы | `PacketContext` (`player()`, `enqueueWork()`) | ✅ есть |
| `KeyMappingRegistry.register` | SDMShopClientKeybinds | `@RegisterContent` на `OpenShopKeyMapping` + `RegisteredKeyMappings.get` | ✅ есть |
| `CommandRegistrationEvent` | SDMShop2 | `@RegisterContent` + `CommandContent` (`SDMShopCommandContent`) | ✅ есть |
| `EventBuses.registerModEventBus` | SDMShop2Forge | не нужен | — |
| `NetworkManager.registerReceiver(raw buf)`, `sendToServer/sendToPlayer(channel, buf)` | свой мост запрос–ответ (AsyncBridge, BlobTransfer) | `@NetworkRequest` + `AsyncRequest` (ответ, таймаут 30 с) и `@NetworkPacket` в `libs/shop/network/requests`; большие данные режет SDMAL (до 32 МиБ). Свой мост удалён | ✅ есть (raw-каналов нет, но они больше не нужны) |
| Хранилища (свои `Repository`, `RepoDefinition`, `RepositoryManager`, реестр) | ShopTable, лимитеры, экономика, валюты | API SDMAL `dev.sixik.sdmal.api.repository` (`Repository`, `RepositoryDefinition`, `RepositoryManager`, `ChangeAwareRepository`, `RepositoryManagerRegistry`). Бэкенды мода `LegacyJsonRepository`/`LegacyMongoRepositoryManager` и `AsyncRepositoryStorage` в `libs/platform/utils/repository` | ⚠ **частично**: JSON/Mongo-бэкенды SDMAL пишут в другом формате (sha256-имена с обёрткой `{key,value}`; `payload_json`), а `RepositoryStorage` пишет синхронно — поэтому оставлены адаптеры со старым форматом |
| `Platform.getConfigFolder()` | SDMShop2, ShopTable, ShopClientCache, SDMEconomyPlatform | `PlatformHooks.get().configDir()` | ❌ **MISSING** |
| `Platform.isModLoaded` | SDMEconomyIntegrations | `PlatformHooks.isModLoaded` | ❌ **MISSING** |
| `Platform.getEnv()` / `EnvType` | SDMShopNetwork | `PlatformHooks.isPhysicalClient` | ❌ **MISSING** |
| `Platform.isDevelopmentEnvironment()` | SDMShopCommands | `PlatformHooks.isDevelopmentEnvironment` | ❌ **MISSING** |
| `@Environment(EnvType.CLIENT)` | ~40 мест | удалены (на работу не влияют) | ❌ **MISSING** |
| `LifecycleEvent.SERVER_BEFORE_START` | SDMPlatform | `PlatformEvents.onServerAboutToStart` (лоадер: Fabric SERVER_STARTING, (Neo)Forge ServerAboutToStartEvent) | ⚠ **частично**: в SDMAL только `ServerEvents.Started`, он срабатывает позже |
| `LifecycleEvent.SERVER_STOPPED` | SDMPlatform | `PlatformEvents.onServerStopped` (лоадер: SERVER_STOPPED / ServerStoppedEvent) | ❌ **MISSING**: в SDMAL только `Stopping` |
| `PlayerEvent.PLAYER_JOIN` | SDMEconomyPlatform | `PlatformEvents.onPlayerJoin` (лоадер: JOIN / PlayerLoggedInEvent) | ❌ **MISSING** |
| `PlayerEvent.PLAYER_QUIT` | SDMEconomyPlatform | `PlatformEvents.onPlayerQuit` из миксина `MixinPlayerList.remove` (HEAD) | ❌ **MISSING** |
| `PlayerEvent.DROP_ITEM` | tests/economy/EconomyTest (debug) | обработчик удалён | ❌ **MISSING** |
| `ClientTickEvent.CLIENT_POST` | SDMShopClientKeybinds | `PlatformEvents.onClientTickEnd` (лоадер) | ❌ **MISSING** |
| `DeferredRegister<SoundEvent>` | ShopSounds | `ShopSounds.registerAll(BiConsumer)`, регистрирует лоадер | ❌ **MISSING**: `@RegisterContent` не поддерживает SoundEvent |
| `EventFactory`, `Event<T>` | SDMShopClient, ShopServerEvents, ShopScriptEvents | локальные `libs/platform/event/Event` и `EventFactory` (тот же API) | ⚠ в SDMAL есть `EventBus`, но с другой моделью (void-события). Скриптовым событиям нужен возврат и прерывание, поэтому оставлена локальная копия |

Платформенный слой: интерфейс `PlatformHooks` (ServiceLoader, реализация в каждом лоадере) и
статический `PlatformEvents`. Лоадеры вызывают `PlatformEvents.fire*` из своих событий.

### Порядок сохранения аккаунтов при остановке

`PLAYER_QUIT` вызывается из миксина в начале `PlayerList.remove(ServerPlayer)`. Этот метод выполняется
для каждого игрока и при обычном выходе, и при остановке сервера (`PlayerList.removeAll`), причём до
`ServerStopped`. Поэтому выгрузка и сохранение аккаунта (`SDMEconomyService.unloadPlayer`) всегда
происходят раньше, чем `SDMPlatform` закрывает экономику и репозитории в `onServerStopped`.
Порядок `Stopping`/`Quit` в SDMAL на это не влияет.

## Ограничения и что не проверено

- **Запуск в игре не проверялся** (ни dev-run, ни в клиенте/на сервере). Проверены только компиляция,
  JAR'ы (метаданные, индексы SDMAL, сервисы, вложенные библиотеки, reobf/refmap для Forge 1.20.1) и
  юнит-тесты `common`.
- **Интеграции** KubeJS, CraftTweaker и FTB Quests задаются по версии и лоадеру
  (`integrations.<mc>.<loader>` в `gradle.properties`, таблица — в [SCRIPTING.md](SCRIPTING.md)).
  Где мода нет, код интеграции исключён из сборки. Различия API между версиями закрыты условиями
  Stonecutter (`FTBQuestsCompat`, `ShopKubeJSPlugin`). В игре интеграции на 1.21.1/26.1.2 не запускались.
- **Формат предметов** "id + nbt" в JSON магазинов на 1.20.5+ хранит NBT патча data components.
  Старый NBT предметов из конфигов 1.20.1 автоматически не мигрирует.
- **Тесты на 26.x** привязывают компоненты предметов вручную (`TestRegistries`): реестры берутся из
  кода, недостающие теги считаются пустыми. В игре компоненты привязывает загрузка датапаков.
- **Транзитивные зависимости** библиотек (например `bson`, `mongodb-driver-core` для
  `mongodb-driver-sync`) не вкладываются. Так было и в исходной сборке на Architectury.
