# Скрипты магазина

Скрипты могут добавлять к товарам свои условия и награды, отменять покупки, менять цены,
запускать акции и работать с балансами SDM Economy. KubeJS, CraftTweaker и Java-моды
регистрируют обработчики в общем реестре `dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts`.

## Поддерживаемые версии

| Minecraft | Fabric | Forge | NeoForge |
| --- | --- | --- | --- |
| 1.20.1 | KubeJS, CraftTweaker, FTB Quests | KubeJS, CraftTweaker, FTB Quests | — |
| 1.21.1 | CraftTweaker, FTB Quests | — | KubeJS, CraftTweaker, FTB Quests |
| 26.1.2 | FTB Quests | — | KubeJS, FTB Quests |
| 26.3 | — | — | — |

Таблица отражает доступность модов для интеграции. Начиная с Minecraft 1.21, KubeJS доступен
только на NeoForge. CraftTweaker не выпущен для 26.x, а на Forge для 1.21 и новее и на Minecraft 26.3
ни одна из этих интеграций не доступна. Java API (`ShopScripts` и `ShopScriptApi`) работает на всех
версиях Minecraft и загрузчиках, которые поддерживает SDMShop2.

Интеграции для сборки задаются в `gradle.properties` через `integrations.<mc>.<loader>` или
общую настройку `integrations.<mc>`. Версии зависимостей указаны в
`common/versions/<mc>/gradle.properties`.

## Как это устроено

- **Условия:** `condition` регистрирует обработчик для `script_id` компонента товара «Скрипт»
  (условие, `sdm:condition_script`). Если для одного ID зарегистрировано несколько обработчиков,
  условие проходит только тогда, когда все они вернули `true`. Если нет ни обработчика для этого ID,
  ни слушателя старого API, условие не проходит.
- **Награды:** `reward` регистрирует обработчик для `script_id` компонента товара «Скрипт»
  (награда, `sdm:reward_script`). Обработчики выполняются по очереди после оплаты. Если обработчик
  награды выбрасывает исключение, покупка отменяется, а оплата возвращается игроку.
- **События действуют для всех товаров:**
  - `beforePurchase` вызывается до проверки условий и оплаты. Вызов `ctx.cancel()` отменяет покупку.
  - `afterPurchase` вызывается после успешной покупки и синхронизации лимитов и балансов.
  - `purchaseFailed` вызывается при неудачной покупке. Причина отказа доступна в `ctx.reason`.
  - `price` вызывается после применения акций, но до итоговой проверки цен. Обработчик получает цены за одну единицу товара.
  - `shopLoaded` вызывается после загрузки магазинов.
- **Ошибки в скриптах** записываются в журнал сервера. Исключение в условии означает, что оно не
  прошло; исключение в `beforePurchase` отменяет покупку. При ошибке в награде оплата возвращается,
  как описано выше. Ошибки в остальных обработчиках событий не мешают вызову следующих обработчиков.
- **При `/reload`:** обработчики KubeJS снимаются и регистрируются заново через `SDMShop.register`.
  CraftTweaker отменяет прежние регистрации через свои undo-действия. При перезагрузке обработчики
  не дублируются.

### Поля контекстов

| Контекст | Поля и методы |
| --- | --- |
| Условие | `player`, `scriptId`, `offerId`, `shopId`; в KubeJS и Java также `offer` и `component` |
| Награда | `player`, `amount`, `scriptId`, `offerId`, `shopId`; в KubeJS и Java также `offer` и `component` |
| Покупка | `player`, `amount`, `costGroup`, `reason`, `offerId`, `shopId`, `cancel()`, `cancelled`; в KubeJS и Java также `offer` |
| Цена | `player` (может быть `null`), `costGroup`, `costs`, `offerId`, `shopId`, `multiplyAll(k)`, `addAll(v)`, `setAll(v)`; в KubeJS и Java также `offer` |
| Элемент `costs` | `type`, `basePrice`, `price` (можно менять), `multiply(k)`, `add(v)` |
| Загрузка магазинов | KubeJS и Java: `server`, `shops`; CraftTweaker: `shopCount` |

`offerId` — это UUID товара в виде строки, в том же формате, который принимают `resetOfferLimits`
и `canPurchase`. `amount` — количество приобретаемых единиц товара. В Java вместо свойств скрипта
вроде `ctx.player` используются методы доступа, например `getPlayer()`.

## Скриптовое условие

Добавьте компонент в массив `components` товара. Значение `script_id` совпадает с ID из вызова
`condition('vip', ...)` в примере KubeJS или `Shop.condition("vip", ...)` в примере CraftTweaker.

```json
{
  "type": "sdm:condition_script",
  "script_id": "vip"
}
```

Условие проверяется на сервере. Чтобы также скрывать товар в интерфейсе, когда условие не выполнено,
добавьте к этому же товару компонент `sdm:hide_render`.

## Скриптовая награда

Добавьте компонент в массив `components` товара. ID `diamonds` соответствует примеру KubeJS;
для примера CraftTweaker ниже используйте `coins`.

```json
{
  "type": "sdm:reward_script",
  "script_id": "diamonds"
}
```

## KubeJS

Поместите скрипты в `kubejs/server_scripts/`.

```js
SDMShop.register(event => {
  // Товары со скриптовым условием "vip" могут купить только игроки с тегом vip.
  event.condition('vip', ctx => ctx.player.tags.contains('vip'))

  // Скриптовая награда с ID "diamonds".
  event.reward('diamonds', ctx => ctx.player.give(Item.of('minecraft:diamond', ctx.amount)))

  // Не больше 64 единиц товара за покупку.
  event.beforePurchase(ctx => {
    if (ctx.amount > 64) ctx.cancel()
  })

  // Скидка 10% для игроков с тегом vip.
  event.price(ctx => {
    if (ctx.player && ctx.player.tags.contains('vip')) ctx.multiplyAll(0.9)
  })

  event.afterPurchase(ctx => console.info(`${ctx.player.username} bought ${ctx.amount} of ${ctx.offerId}`))
  event.purchaseFailed(ctx => console.info(`Purchase failed: ${ctx.reason}`))
})

// SDMShopAPI доступен и за пределами SDMShop.register.
PlayerEvents.loggedIn(event => {
  SDMShopAPI.triggerPlayerPromo(event.player, 'welcome')
  if (SDMShopAPI.getBalance(event.player, 'sdm:coin') < 10) {
    SDMShopAPI.deposit(event.player, 'sdm:coin', 10)
  }
})
```

## CraftTweaker

```zenscript
import mods.sdmshop.Shop;
import mods.sdmshop.ConditionContext;
import mods.sdmshop.RewardContext;
import mods.sdmshop.PurchaseContext;
import mods.sdmshop.PriceContext;

Shop.condition("vip", (ctx as ConditionContext) => ctx.player.creative);

Shop.reward("coins", (ctx as RewardContext) => {
    Shop.deposit(ctx.player, "sdm:coin", 5 * ctx.amount);
});

Shop.beforePurchase((ctx as PurchaseContext) => {
    if (ctx.amount > 64) ctx.cancel();
});

Shop.price((ctx as PriceContext) => {
    for cost in ctx.costs {
        if (cost.type == "sdm:cost_money") cost.price = cost.price * 0.9;
    }
});
```

Старый класс `mods.sdmshop.scripting.ShopScripting` оставлен для совместимости и содержит только
методы акций и лимитов. Для регистрации обработчиков используйте `mods.sdmshop.Shop`.

## Методы `SDMShopAPI` и `Shop`

| Группа | Методы |
| --- | --- |
| Акции | `triggerGlobalPromo(id)`, `triggerPlayerPromo(player, id)`, `stopGlobalPromoTrigger(id)`, `stopPlayerPromoTrigger(player, id)`, `activateGlobalPromo(id, ms)`, `activatePlayerPromo(player, id, ms)`, `deactivateGlobalPromo(id)`, `deactivatePlayerPromo(player, id)`, `isGlobalPromoActive(id)`, `isPlayerPromoActive(player, id)` |
| Лимиты | `resetOfferLimits(offerId)`, `resetWorldLimits(offerId)`, `resetPlayerLimits(player, offerId)`, `canPurchase(player, offerId, amount)`, `getAvailableLimit(player, offerId)`, `syncLimiterData(player)` |
| Экономика | `getBalance(player, currencyId)`, `hasBalance(player, currencyId, amount)`, `deposit(player, currencyId, amount)`, `withdraw(player, currencyId, amount)`, `formatCurrency(currencyId, amount)` |

Пустой `currencyId` означает валюту по умолчанию — `sdm:coin`. Если баланса не хватает,
`withdraw` возвращает `false` и не меняет баланс.

## Java

```java
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;

ScriptRegistration registration = ShopScripts.condition(ScriptSource.JAVA, "vip",
        ctx -> ctx.getPlayer().getTags().contains("vip"));
ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.multiplyAll(0.9));

// Снимите обработчик условия, когда он больше не нужен.
registration.remove();
```

Обработчики, зарегистрированные с `ScriptSource.JAVA`, не снимаются автоматически.

Слушатели старых событий `ShopScriptEvents` (`SCRIP_CONDITION_EVENT` и другие) по-прежнему вызываются
и очищаются при `/reload`. Если к условию применяются и новые, и старые обработчики, пройти должны обе группы.

## FTB Quests

На версиях с интеграцией FTB Quests доступны задание и награда **SDM Economy Currency**.
Задание списывает указанную сумму валюты, награда её начисляет. Для награды также можно настроить
случайный бонус.

## Ошибка покупки

`purchaseFailed` передаёт одну из следующих причин в `ctx.reason`: `INVALID_INPUT`, `SCRIPT_CANCELLED`,
`CONDITION_FAILED`, `LIMIT_FAILED`, `NO_COST_GROUP`, `INVALID_COST`, `CANNOT_PAY`, `PAYMENT_FAILED`
или `REWARD_FAILED`.

## Практические советы

- Используйте уникальные ID скриптов, например `my_mod:vip_stage`, чтобы не привязать к одному ID обработчики с разным назначением.
- Для стандартных скидок используйте `sdm:discount` или `sdm:price_modifier`. Используйте `price`, если логику нельзя выразить JSON-компонентами.
- `canPurchase` проверяет только лимиты покупки, а не оплату или другие условия. Если UUID товара неверный или товар не найден, `canPurchase` возвращает `false`, а `getAvailableLimit` — `0`.
