# SDMShop2 — Script API

Scripts can add custom conditions and rewards to offers, cancel purchases, change prices, trigger
promotions, and manage SDM Economy balances. KubeJS, CraftTweaker, and Java mods all register
handlers in the same registry: `dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts`.

## Availability

| Minecraft | Fabric | Forge | NeoForge |
| --- | --- | --- | --- |
| 1.20.1 | KubeJS, CraftTweaker, FTB Quests | KubeJS, CraftTweaker, FTB Quests | — |
| 1.21.1 | CraftTweaker, FTB Quests | — | KubeJS, CraftTweaker, FTB Quests |
| 26.1.2 | FTB Quests | — | KubeJS, FTB Quests |
| 26.3 | — | — | — |

The table reflects the availability of the integration mods. Starting with Minecraft 1.21,
KubeJS is available only on NeoForge. CraftTweaker is not available for 26.x, and none of these
integrations are available on Forge for 1.21 and later or on Minecraft 26.3. The Java API
(`ShopScripts` and `ShopScriptApi`) works on all Minecraft versions and loaders supported by SDMShop2.

Build integrations are configured in `gradle.properties` via `integrations.<mc>.<loader>` or the
version-wide fallback `integrations.<mc>`. Dependency versions are defined in
`common/versions/<mc>/gradle.properties`.

## How It Works

- **Conditions:** `condition` registers a handler for the `script_id` of an offer's Script condition
  component (`sdm:condition_script`). If multiple handlers are registered for the same ID, they must
  all pass. With no matching handler and no legacy listener, the condition fails.
- **Rewards:** `reward` registers a handler for the `script_id` of an offer's Script reward component
  (`sdm:reward_script`). Handlers run in order after payment. If a reward handler throws an
  exception, the purchase fails and the payment is refunded.
- **Events apply to all offers:**
  - `beforePurchase` runs before conditions and payment. Call `ctx.cancel()` to cancel the purchase.
  - `afterPurchase` runs after a successful purchase, once limits and balances have been synced.
  - `purchaseFailed` runs when a purchase fails. The failure reason is in `ctx.reason`.
  - `price` runs after promotion effects and before final price validation. It receives prices per offer unit.
  - `shopLoaded` runs after the shops are loaded.
- **Script errors** are logged on the server. An exception in a condition makes it fail; an exception
  in `beforePurchase` cancels the purchase. A failed reward triggers a refund as described above.
  Exceptions in the other event handlers are logged without stopping the remaining handlers.
- **On `/reload`:** KubeJS handlers are removed and registered again through `SDMShop.register`.
  CraftTweaker removes its previous registrations through undo actions. Handlers do not accumulate
  across reloads.

### Context Fields

| Context | Fields and methods |
| --- | --- |
| Condition | `player`, `scriptId`, `offerId`, `shopId`; KubeJS/Java also expose `offer` and `component` |
| Reward | `player`, `amount`, `scriptId`, `offerId`, `shopId`; KubeJS/Java also expose `offer` and `component` |
| Purchase | `player`, `amount`, `costGroup`, `reason`, `offerId`, `shopId`, `cancel()`, `cancelled`; KubeJS/Java also expose `offer` |
| Price | `player` (may be `null`), `costGroup`, `costs`, `offerId`, `shopId`, `multiplyAll(k)`, `addAll(v)`, `setAll(v)`; KubeJS/Java also expose `offer` |
| Entry in `costs` | `type`, `basePrice`, `price` (writable), `multiply(k)`, `add(v)` |
| Shop load | KubeJS/Java: `server`, `shops`; CraftTweaker: `shopCount` |

`offerId` is the offer's UUID as a string, which is also the format expected by `resetOfferLimits`
and `canPurchase`. `amount` is the number of offer units being purchased. Java code uses accessors
such as `getPlayer()` rather than script properties such as `ctx.player`.

## KubeJS

Place scripts in `kubejs/server_scripts/`.

```js
SDMShop.register(event => {
  // Only players with the vip tag can buy offers with the Script condition ID "vip".
  event.condition('vip', ctx => ctx.player.tags.contains('vip'))

  // Script reward with the ID "diamonds".
  event.reward('diamonds', ctx => ctx.player.give(Item.of('minecraft:diamond', ctx.amount)))

  // Limit each purchase to 64 units.
  event.beforePurchase(ctx => {
    if (ctx.amount > 64) ctx.cancel()
  })

  // Apply a 10% discount for players with the vip tag.
  event.price(ctx => {
    if (ctx.player && ctx.player.tags.contains('vip')) ctx.multiplyAll(0.9)
  })

  event.afterPurchase(ctx => console.info(`${ctx.player.username} bought ${ctx.amount} of ${ctx.offerId}`))
  event.purchaseFailed(ctx => console.info(`Purchase failed: ${ctx.reason}`))
})

// SDMShopAPI is also available outside SDMShop.register.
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

The legacy class `mods.sdmshop.scripting.ShopScripting` is kept for compatibility and provides only
promotion and limit methods. Use `mods.sdmshop.Shop` to register handlers.

## `SDMShopAPI` / `Shop` Methods

| Group | Methods |
| --- | --- |
| Promotions | `triggerGlobalPromo(id)`, `triggerPlayerPromo(player, id)`, `stopGlobalPromoTrigger(id)`, `stopPlayerPromoTrigger(player, id)`, `activateGlobalPromo(id, ms)`, `activatePlayerPromo(player, id, ms)`, `deactivateGlobalPromo(id)`, `deactivatePlayerPromo(player, id)`, `isGlobalPromoActive(id)`, `isPlayerPromoActive(player, id)` |
| Limits | `resetOfferLimits(offerId)`, `resetWorldLimits(offerId)`, `resetPlayerLimits(player, offerId)`, `canPurchase(player, offerId, amount)`, `getAvailableLimit(player, offerId)`, `syncLimiterData(player)` |
| Economy | `getBalance(player, currencyId)`, `hasBalance(player, currencyId, amount)`, `deposit(player, currencyId, amount)`, `withdraw(player, currencyId, amount)`, `formatCurrency(currencyId, amount)` |

An empty `currencyId` selects the default currency, `sdm:coin`. If the balance is too low,
`withdraw` returns `false` without changing the balance.

## Java

```java
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;

ScriptRegistration registration = ShopScripts.condition(ScriptSource.JAVA, "vip",
        ctx -> ctx.getPlayer().getTags().contains("vip"));
ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.multiplyAll(0.9));

// Remove the condition handler when it is no longer needed.
registration.remove();
```

Handlers registered with `ScriptSource.JAVA` are never removed automatically.

Legacy `ShopScriptEvents` listeners (`SCRIP_CONDITION_EVENT` and others) still run and are cleared
on `/reload`. If both new and legacy condition handlers apply, both sets must pass.

## FTB Quests

Where the FTB Quests integration is available, it adds an **SDM Economy Currency** task and reward.
The task deducts the specified amount of currency, and the reward grants it. You can also configure
an optional random bonus for the reward.
