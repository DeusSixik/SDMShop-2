# Shop Scripting

Scripts can add custom conditions and rewards to offers, cancel purchases, change prices, trigger
promotions, and manage SDM Economy balances. KubeJS, CraftTweaker, and Java mods all register
handlers in the same registry: <code>dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts</code>.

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
(<code>ShopScripts</code> and <code>ShopScriptApi</code>) works on all Minecraft versions and loaders supported by SDMShop2.

Build integrations are configured in <code>gradle.properties</code> via <code>integrations.<mc>.<loader></code> or the
version-wide fallback <code>integrations.<mc></code>. Dependency versions are defined in
<code>common/versions/<mc>/gradle.properties</code>.

## How It Works

- **Conditions:** <code>condition</code> registers a handler for the <code>script_id</code> of an offer's Script condition
  component (<code>sdm:condition_script</code>). If multiple handlers are registered for the same ID, they must
  all pass. With no matching handler and no legacy listener, the condition fails.
- **Rewards:** <code>reward</code> registers a handler for the <code>script_id</code> of an offer's Script reward component
  (<code>sdm:reward_script</code>). Handlers run in order after payment. If a reward handler throws an
  exception, the purchase fails and the payment is refunded.
- **Events apply to all offers:**
  - <code>beforePurchase</code> runs before conditions and payment. Call <code>ctx.cancel()</code> to cancel the purchase.
  - <code>afterPurchase</code> runs after a successful purchase, once limits and balances have been synced.
  - <code>purchaseFailed</code> runs when a purchase fails. The failure reason is in <code>ctx.reason</code>.
  - <code>price</code> runs after promotion effects and before final price validation. It receives prices per offer unit.
  - <code>shopLoaded</code> runs after the shops are loaded.
- **Script errors** are logged on the server. An exception in a condition makes it fail; an exception
  in <code>beforePurchase</code> cancels the purchase. A failed reward triggers a refund as described above.
  Exceptions in the other event handlers are logged without stopping the remaining handlers.
- **On <code>/reload</code>:** KubeJS handlers are removed and registered again through <code>SDMShop.register</code>.
  CraftTweaker removes its previous registrations through undo actions. Handlers do not accumulate
  across reloads.

### Context Fields

| Context | Fields and methods |
| --- | --- |
| Condition | <code>player</code>, <code>scriptId</code>, <code>offerId</code>, <code>shopId</code>; KubeJS/Java also expose <code>offer</code> and <code>component</code> |
| Reward | <code>player</code>, <code>amount</code>, <code>scriptId</code>, <code>offerId</code>, <code>shopId</code>; KubeJS/Java also expose <code>offer</code> and <code>component</code> |
| Purchase | <code>player</code>, <code>amount</code>, <code>costGroup</code>, <code>reason</code>, <code>offerId</code>, <code>shopId</code>, <code>cancel()</code>, <code>cancelled</code>; KubeJS/Java also expose <code>offer</code> |
| Price | <code>player</code> (may be <code>null</code>), <code>costGroup</code>, <code>costs</code>, <code>offerId</code>, <code>shopId</code>, <code>multiplyAll(k)</code>, <code>addAll(v)</code>, <code>setAll(v)</code>; KubeJS/Java also expose <code>offer</code> |
| Entry in <code>costs</code> | <code>type</code>, <code>basePrice</code>, <code>price</code> (writable), <code>multiply(k)</code>, <code>add(v)</code> |
| Shop load | KubeJS/Java: <code>server</code>, <code>shops</code>; CraftTweaker: <code>shopCount</code> |

<code>offerId</code> is the offer's UUID as a string, which is also the format expected by <code>resetOfferLimits</code>
and <code>canPurchase</code>. <code>amount</code> is the number of offer units being purchased. Java code uses accessors
such as <code>getPlayer()</code> rather than script properties such as <code>ctx.player</code>.

## Script Condition

Add this component to the offer's <code>components</code> array. The <code>script_id</code> matches <code>condition('vip', ...)</code>
in the KubeJS example or <code>Shop.condition("vip", ...)</code> in the CraftTweaker example.

~~~json
{
  "type": "sdm:condition_script",
  "script_id": "vip"
}
~~~

The condition runs on the server. To also hide the offer when the condition fails, add
<code>sdm:hide_render</code> to the same offer.

## Script Reward

Add this component to the offer's <code>components</code> array. The ID <code>diamonds</code> matches the KubeJS example;
use <code>coins</code> instead for the CraftTweaker example below.

~~~json
{
  "type": "sdm:reward_script",
  "script_id": "diamonds"
}
~~~

## KubeJS

Place scripts in <code>kubejs/server_scripts/</code>.

~~~js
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
~~~

## CraftTweaker

~~~zenscript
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
~~~

The legacy class <code>mods.sdmshop.scripting.ShopScripting</code> is kept for compatibility and provides only
promotion and limit methods. Use <code>mods.sdmshop.Shop</code> to register handlers.

## <code>SDMShopAPI</code> / <code>Shop</code> Methods

| Group | Methods |
| --- | --- |
| Promotions | <code>triggerGlobalPromo(id)</code>, <code>triggerPlayerPromo(player, id)</code>, <code>stopGlobalPromoTrigger(id)</code>, <code>stopPlayerPromoTrigger(player, id)</code>, <code>activateGlobalPromo(id, ms)</code>, <code>activatePlayerPromo(player, id, ms)</code>, <code>deactivateGlobalPromo(id)</code>, <code>deactivatePlayerPromo(player, id)</code>, <code>isGlobalPromoActive(id)</code>, <code>isPlayerPromoActive(player, id)</code> |
| Limits | <code>resetOfferLimits(offerId)</code>, <code>resetWorldLimits(offerId)</code>, <code>resetPlayerLimits(player, offerId)</code>, <code>canPurchase(player, offerId, amount)</code>, <code>getAvailableLimit(player, offerId)</code>, <code>syncLimiterData(player)</code> |
| Economy | <code>getBalance(player, currencyId)</code>, <code>hasBalance(player, currencyId, amount)</code>, <code>deposit(player, currencyId, amount)</code>, <code>withdraw(player, currencyId, amount)</code>, <code>formatCurrency(currencyId, amount)</code> |

An empty <code>currencyId</code> selects the default currency, <code>sdm:coin</code>. If the balance is too low,
<code>withdraw</code> returns <code>false</code> without changing the balance.

## Java

~~~java
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;

ScriptRegistration registration = ShopScripts.condition(ScriptSource.JAVA, "vip",
        ctx -> ctx.getPlayer().getTags().contains("vip"));
ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.multiplyAll(0.9));

// Remove the condition handler when it is no longer needed.
registration.remove();
~~~

Handlers registered with <code>ScriptSource.JAVA</code> are never removed automatically.

Legacy <code>ShopScriptEvents</code> listeners (<code>SCRIP_CONDITION_EVENT</code> and others) still run and are cleared
on <code>/reload</code>. If both new and legacy condition handlers apply, both sets must pass.

## FTB Quests

Where the FTB Quests integration is available, it adds an **SDM Economy Currency** task and reward.
The task deducts the specified amount of currency, and the reward grants it. You can also configure
an optional random bonus for the reward.

## Purchase Failure

<code>purchaseFailed</code> reports one of these reasons in <code>ctx.reason</code>: <code>INVALID_INPUT</code>, <code>SCRIPT_CANCELLED</code>,
<code>CONDITION_FAILED</code>, <code>LIMIT_FAILED</code>, <code>NO_COST_GROUP</code>, <code>INVALID_COST</code>, <code>CANNOT_PAY</code>, <code>PAYMENT_FAILED</code>,
or <code>REWARD_FAILED</code>.

## Practical Tips

- Use unique script IDs such as <code>my_mod:vip_stage</code> to avoid registering unrelated handlers for the same ID.
- Use <code>sdm:discount</code> or <code>sdm:price_modifier</code> for standard discounts. Use <code>price</code> when the logic cannot be expressed with JSON components.
- <code>canPurchase</code> checks purchase limits, not payment or other conditions. For an invalid or unknown offer UUID, <code>canPurchase</code> returns <code>false</code> and <code>getAvailableLimit</code> returns <code>0</code>.
