package dev.sixik.sdmshop2.libs.shop.components.money;

import dev.sixik.sdmshop2.libs.sdmeconomy.*;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopCurrencyWidgets;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopRenderWidgets;
import dev.sixik.sdmshop2.libs.shop.components.api.IComponentType;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentConfig;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentConfigOptions;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentNumberRange;
import dev.sixik.sdmshop2.libs.shop.serializer.ComponentSerializer;
import dev.sixik.sdmshop2.libs.shop.serializer.SerializedComponentType;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs;
import dev.sixik.unigui.api.widget.Widget;

import lombok.Getter;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;

public class MoneyRewardComponent extends RewardComponent {

    public static final IComponentType<MoneyRewardComponent> TYPE = new Type();

    @Getter
    @ComponentConfig(translationKey = "shop.component.reward.money.money_id")
    @ComponentConfigOptions(provider = "sdm:money_ids")
    private ResourceLocation moneyId;

    @Getter
    @ComponentConfig(translationKey = "shop.component.reward.money.amount")
    @ComponentNumberRange(doubleMin = 0)
    private double amount;

    public MoneyRewardComponent() {
        this(EMPTY, 0);
    }

    public MoneyRewardComponent(ResourceLocation moneyId, double amount) {
        this.moneyId = moneyId == null ? EMPTY : moneyId;
        this.amount = amount;
    }

    @Override
    public void reward(ServerPlayer player, int inAmount) {
        /*
           Умножаем в BigDecimal: amount * inAmount в double давал шум
           (0.1 * 3 = 0.30000000000000004), который попадал на баланс.
        */
        final BigDecimal unit = MoneyCostComponent.toPrice(amount);
        if (player == null || unit == null || inAmount <= 0) {
            return;
        }
        final BigDecimal value = unit.multiply(BigDecimal.valueOf(inAmount));
        if (value.signum() == 0) {
            return;
        }

        final IExternalCurrency external = SDMEconomyCurrencyRegistry.getCurrency(moneyId);
        if (external != null) {
            external.deposit(player, value);
            return;
        }

        SDMEconomyService.getInstance()
                .getAccount(player.getGameProfile().getId())
                .modify(MoneyCostComponent.storedCurrency(moneyId), value);
    }

    @Override
    public IComponentType<?> getType() {
        return TYPE;
    }

    @Override
    @Environment(EnvType.CLIENT)
    public @Nullable Widget createRender() {
        return ShopRenderWidgets.cost(
                ShopCurrencyWidgets.icon(moneyId), ShopOfferPresentation.formatAmount(amount));
    }

    private static class Type extends SerializedComponentType<MoneyRewardComponent> {

        private static final ResourceLocation ID = new ResourceLocation("sdm", "reward_money");
        private static final ComponentSerializer<MoneyRewardComponent> SERIALIZER =
                ComponentSerializer.<MoneyRewardComponent>create()
                        .addRequired(
                                "money_id",
                                FieldCodecs.RESOURCE_LOCATION,
                                MoneyRewardComponent::getMoneyId,
                                (component, value) -> component.moneyId = value == null ? EMPTY : value)
                        .addRequired(
                                "amount",
                                FieldCodecs.DOUBLE,
                                MoneyRewardComponent::getAmount,
                                (component, value) -> component.amount = value);

        private Type() {
            super(MoneyRewardComponent::new, SERIALIZER);
        }

        @Override
        public ResourceLocation getId() {
            return ID;
        }

        @Override
        public MoneyRewardComponent createFromBuilder(Object... args) {
            if (args.length != 2)
                throw new IllegalArgumentException(
                        "MoneyRewardComponent.createFromBuilder() takes 2 arguments"
                            + " (String/ResourceLocation, double)");

            Object obj = args[0];
            return new MoneyRewardComponent(
                    obj instanceof ResourceLocation
                            ? (ResourceLocation) obj
                            : ResourceLocation.tryParse((String) obj),
                    (double) args[1]);
        }
    }
}
