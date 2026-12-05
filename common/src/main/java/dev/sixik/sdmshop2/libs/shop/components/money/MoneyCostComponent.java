package dev.sixik.sdmshop2.libs.shop.components.money;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.sdmeconomy.*;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopCurrencyWidgets;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.IComponentType;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentConfig;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentConfigOptions;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentNumberRange;
import dev.sixik.sdmshop2.libs.shop.serializer.ComponentSerializer;
import dev.sixik.sdmshop2.libs.shop.serializer.SerializedComponentType;
import dev.sixik.unigui.api.widget.Widget;

import lombok.Getter;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

public class MoneyCostComponent extends CostComponent {

    public static final IComponentType<MoneyCostComponent> TYPE = new Type();

    /**
     * Количество знаков после запятой, до которого округляется цена из {@code double}.
     * Убирает "шум" двоичной арифметики (0.1 + 0.2 = 0.30000000000000004) из вычисленных скидок.
     */
    public static final int PRICE_SCALE = 10;

    /**
     * @deprecated общий изменяемый экземпляр: {@link #storedCurrency(ResourceLocation)} менял его ID,
     * и ранее полученные ссылки начинали указывать на другую валюту. Больше не используется.
     */
    @Deprecated
    public static final ThreadLocal<DynamicStoredCurrency> DYNAMIC_CURRENCY =
            ThreadLocal.withInitial(() -> new DynamicStoredCurrency(EMPTY));

    @Getter
    @ComponentConfig(translationKey = "shop.component.cost.money.money_id")
    @ComponentConfigOptions(provider = "sdm:money_ids")
    private ResourceLocation moneyId;

    @Getter
    @ComponentConfig(translationKey = "shop.component.cost.money.amount")
    @ComponentNumberRange(doubleMin = 0)
    private double amount;

    public MoneyCostComponent() {
        this(EMPTY, 0);
    }

    public MoneyCostComponent(ResourceLocation moneyId, double amount) {
        this.moneyId = moneyId == null ? EMPTY : moneyId;
        this.amount = amount;
    }

    @Override
    public boolean canPay(Player player, double actualPrice) {
        final BigDecimal price = toPrice(actualPrice);
        if (player == null || price == null) {
            return false;
        }

        final Map<ResourceLocation, IExternalCurrency> currencies =
                player.isLocalPlayer()
                        ? SDMEconomyServiceClient.getAllExternalCurrencies()
                        : SDMEconomyCurrencyRegistry.getCurrenciesMap();

        /*
           Проверяем, хватает ли баланса на актуальную цену (actualPrice), а не на базовую (amount).
           Сравнение идёт в BigDecimal: doubleValue() округлял баланс и мог разрешить покупку,
           на которую денег не хватает.
        */
        final IExternalCurrency external = currencies.get(moneyId);
        if (external != null) {
            final BigDecimal balance = external.getBalance(player);
            return balance != null && balance.compareTo(price) >= 0;
        }

        final BankAccount account =
                player.isLocalPlayer()
                        ? SDMEconomyServiceClient.getInstanceClient().getBankAccount()
                        : SDMEconomyService.getInstance()
                                .getAccount(player.getGameProfile().getId());

        return account.getBalance(storedCurrency(moneyId)).compareTo(price) >= 0;
    }

    @Override
    public void pay(Player player, double actualPrice) {
        tryPay(player, actualPrice);
    }

    @Override
    public boolean tryPay(Player player, double actualPrice) {
        if (player.isLocalPlayer()) {
            SDMShop2.LOGGER.warn("Call Pay methods on client!");
            return false;
        }

        /*
           Мы конвертируем в BigDecimal именно actualPrice,
           Чтобы списать ровно ту сумму, которую насчитал процессор скидок.
        */
        final BigDecimal value = toPrice(actualPrice);
        if (value == null) {
            return false;
        }

        if (value.signum() == 0) {
            return true;
        }

        final IExternalCurrency external = SDMEconomyCurrencyRegistry.getCurrency(moneyId);
        if (external != null) {
            return external.withdraw((ServerPlayer) player, value);
        }

        /*
           Проверка баланса и списание — одна атомарная операция: canPay() + modify() позволяли
           двум параллельным покупкам увести баланс в минус.
        */
        return SDMEconomyService.getInstance()
                .getAccount(player.getGameProfile().getId())
                .tryWithdraw(storedCurrency(moneyId), value);
    }

    @Override
    public void refund(Player player, double actualPrice) {
        if (player == null || player.isLocalPlayer()) {
            return;
        }

        final BigDecimal value = toPrice(actualPrice);
        if (value == null || value.signum() == 0) {
            return;
        }

        final IExternalCurrency external = SDMEconomyCurrencyRegistry.getCurrency(moneyId);
        if (external != null) {
            external.deposit((ServerPlayer) player, value);
            return;
        }

        SDMEconomyService.getInstance()
                .getAccount(player.getGameProfile().getId())
                .modify(storedCurrency(moneyId), value);
    }

    @Override
    public double getBaseAmount() {
        return amount;
    }

    @Override
    public IComponentType<?> getType() {
        return TYPE;
    }

    @Override
    @Environment(EnvType.CLIENT)
    public Widget getRenderIcon() {
        return ShopCurrencyWidgets.icon(moneyId);
    }

    @Override
    public Component getDisplayName() {
        final ICurrency money = SDMEconomyServiceClient.getCurrency(moneyId);
        if (money == null) return Component.empty();

        return money.getDisplayName();
    }

    /**
     * Возвращает зарегистрированную хранимую валюту или новую {@link DynamicStoredCurrency}
     * для незарегистрированного ID. Каждый вызов для неизвестной валюты создаёт отдельный объект,
     * поэтому возвращённая ссылка не меняется при следующих вызовах.
     */
    public static IStoredCurrency storedCurrency(ResourceLocation moneyId) {
        final ResourceLocation id = moneyId == null ? EMPTY : moneyId;
        IStoredCurrency storedCurrency = SDMEconomyCurrencyRegistry.getStoredCurrency(id);
        return storedCurrency == null ? new DynamicStoredCurrency(id) : storedCurrency;
    }

    /**
     * Переводит цену из {@code double} в денежную сумму.
     *
     * @return сумма, округлённая до {@link #PRICE_SCALE} знаков, или {@code null}, если цена
     *     отрицательна, NaN или бесконечна
     */
    public static BigDecimal toPrice(double price) {
        if (!Double.isFinite(price) || price < 0) {
            return null;
        }

        final BigDecimal value = BigDecimal.valueOf(price).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
        return value.signum() == 0 ? BigDecimal.ZERO : value.stripTrailingZeros();
    }

    private static class Type extends SerializedComponentType<MoneyCostComponent> {

        private static final ResourceLocation ID = new ResourceLocation("sdm", "cost_money");
        private static final ComponentSerializer<MoneyCostComponent> SERIALIZER =
                ComponentSerializer.<MoneyCostComponent>create()
                        .addRequired(
                                "money_id",
                                dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs
                                        .RESOURCE_LOCATION,
                                MoneyCostComponent::getMoneyId,
                                (component, value) ->
                                        component.moneyId = value == null ? EMPTY : value)
                        .addRequired(
                                "amount",
                                dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs.DOUBLE,
                                MoneyCostComponent::getAmount,
                                (component, value) -> component.amount = value);

        private Type() {
            super(MoneyCostComponent::new, SERIALIZER);
        }

        @Override
        public ResourceLocation getId() {
            return ID;
        }

        @Override
        public MoneyCostComponent createFromBuilder(Object... args) {
            if (args.length != 2 && args.length != 3)
                throw new IllegalArgumentException(
                        "MoneyCostComponent.createFromBuilder() takes 2 or 3 arguments"
                            + " (String/ResourceLocation, double, (Optional) String)");

            Object obj = args[0];
            final var component =
                    new MoneyCostComponent(
                            obj instanceof ResourceLocation
                                    ? (ResourceLocation) obj
                                    : ResourceLocation.tryParse((String) obj),
                            (double) args[1]);
            if (args.length == 3) component.setGroupId((String) args[2]);

            return component;
        }
    }
}
