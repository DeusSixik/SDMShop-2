# SDMShop2 — Script API

Скрипты могут добавлять свои условия и награды к товарам, отменять покупки, менять цены,
запускать акции и работать с балансами SDM Economy. Один и тот же API доступен из KubeJS,
CraftTweaker и Java-модов: все они регистрируют обработчики в общем реестре
`dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts`.

## Где доступно

| Minecraft | Fabric | Forge | NeoForge |
|---|---|---|---|
| 1.20.1 | KubeJS, CraftTweaker, FTB Quests | KubeJS, CraftTweaker, FTB Quests | — |
| 1.21.1 | CraftTweaker, FTB Quests | — | KubeJS, CraftTweaker, FTB Quests |
| 26.1.2 | FTB Quests | — | KubeJS, FTB Quests |
| 26.3 | — | — | — |

Таблица повторяет наличие самих модов. KubeJS для 1.21+ выходит только под NeoForge,
CraftTweaker не вышел для 26.x, а под Forge 1.21+ и Minecraft 26.3 этих модов нет вообще.
Java API (`ShopScripts`, `ShopScriptApi`) работает на всех версиях и лоадерах.

Интеграции включаются в `gradle.properties` (`integrations.<mc>.<loader>`). Их версии лежат в
`common/versions/<mc>/gradle.properties`.

## Как это устроено

- **Условие** (`condition`) привязывается к id скрипта. Этот id указывается в компоненте товара
  «Скрипт» (условие, `sdm:condition_script`). Если на один id повешено несколько обработчиков,
  условие проходит, только когда прошли все.
- **Награда** (`reward`) тоже привязывается к id скрипта, через компонент «Скрипт»
  (награда, `sdm:reward_script`). Обработчики выполняются по очереди. Если обработчик бросит
  ошибку, покупка отменяется, а оплата возвращается игроку.
- **События** для всех товаров:
  - `beforePurchase` — до проверок и оплаты, `ctx.cancel()` отменяет покупку;
  - `afterPurchase` — после успешной покупки;
  - `purchaseFailed` — покупка сорвалась, причина в `ctx.reason`;
  - `price` — цена после акций, указана за одну единицу товара;
  - `shopLoaded` — магазины загружены.
- **Ошибки в скриптах** пишутся в лог сервера и не роняют его. Упавшее условие считается
  непройденным, упавший `beforePurchase` отменяет покупку, остальные упавшие обработчики пропускаются.
- **При `/reload`:**
  - обработчики KubeJS снимаются и регистрируются заново в `SDMShop.register`;
  - обработчики CraftTweaker откатываются через undo-действия CraftTweaker.

  Дублей после перезагрузки нет.

### Поля контекстов

| Контекст | Поля |
|---|---|
| условие | `player`, `scriptId`, `offerId`, `shopId`, `offer`, `component` |
| награда | `player`, `amount`, `scriptId`, `offerId`, `shopId`, `offer`, `component` |
| покупка | `player`, `amount`, `costGroup`, `reason`, `offerId`, `shopId`, `offer`, `cancel()`, `cancelled` |
| цена | `player` (может быть `null`), `costGroup`, `costs[]`, `offerId`, `shopId`, `multiplyAll(k)`, `addAll(v)`, `setAll(v)` |
| стоимость в `costs` | `type`, `basePrice`, `price` (можно менять), `multiply(k)`, `add(v)` |
| загрузка | KubeJS/Java: `server`, `shops`; CraftTweaker: `shopCount` |

`offerId` — это UUID товара строкой, тот же, что принимают `resetOfferLimits` и `canPurchase`.

## KubeJS

Скрипты кладутся в `kubejs/server_scripts/`.

```js
SDMShop.register(event => {
  // Товар с компонентом «Скрипт» (условие) и id "vip" виден и покупается только игроками с тегом vip
  event.condition('vip', ctx => ctx.player.tags.contains('vip'))

  // Компонент «Скрипт» (награда) с id "diamonds"
  event.reward('diamonds', ctx => ctx.player.give(Item.of('minecraft:diamond', ctx.amount)))

  // Не больше 64 штук за раз
  event.beforePurchase(ctx => {
    if (ctx.amount > 64) ctx.cancel()
  })

  // Скидка 10% для vip
  event.price(ctx => {
    if (ctx.player && ctx.player.tags.contains('vip')) ctx.multiplyAll(0.9)
  })

  event.afterPurchase(ctx => console.info(`${ctx.player.username} bought ${ctx.amount} of ${ctx.offerId}`))
  event.purchaseFailed(ctx => console.info(`purchase failed: ${ctx.reason}`))
})

// SDMShopAPI доступен в любом скрипте, не только в SDMShop.register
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
        if (cost.type == "sdm:cost_currency") cost.price = cost.price * 0.9;
    }
});
```

Старый класс `mods.sdmshop.scripting.ShopScripting` оставлен ради совместимости, в нём только
методы акций и лимитов. Для обработчиков используйте `mods.sdmshop.Shop`.

## Методы `SDMShopAPI` / `Shop`

| Группа | Методы |
|---|---|
| Акции | `triggerGlobalPromo(id)`, `triggerPlayerPromo(player, id)`, `stopGlobalPromoTrigger(id)`, `stopPlayerPromoTrigger(player, id)`, `activateGlobalPromo(id, ms)`, `activatePlayerPromo(player, id, ms)`, `deactivateGlobalPromo(id)`, `deactivatePlayerPromo(player, id)`, `isGlobalPromoActive(id)`, `isPlayerPromoActive(player, id)` |
| Лимиты | `resetOfferLimits(offerId)`, `resetWorldLimits(offerId)`, `resetPlayerLimits(player, offerId)`, `canPurchase(player, offerId, amount)`, `getAvailableLimit(player, offerId)`, `syncLimiterData(player)` |
| Экономика | `getBalance(player, currencyId)`, `hasBalance(player, currencyId, amount)`, `deposit(player, currencyId, amount)`, `withdraw(player, currencyId, amount)`, `formatCurrency(currencyId, amount)` |

Пустой `currencyId` означает базовую монету `sdm:coin`. `withdraw` списывает только если хватает
баланса, иначе возвращает `false` и ничего не меняет.

## Java

```java
ScriptRegistration reg = ShopScripts.condition(ScriptSource.JAVA, "vip",
        ctx -> ctx.getPlayer().getTags().contains("vip"));
ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.multiplyAll(0.9));
// ...
reg.remove();
```

Обработчики с источником `JAVA` никогда не снимаются автоматически.

Старые события `ShopScriptEvents` (`SCRIP_CONDITION_EVENT` и другие) по-прежнему вызываются и
очищаются при `/reload`. Если для id есть и новые, и старые обработчики условия, должны пройти и те, и другие.

## FTB Quests

На всех версиях с FTB Quests есть задание и награда «SDM Economy currency». Задание списывает
указанную сумму валюты, награда начисляет её; к награде можно добавить случайный бонус.
