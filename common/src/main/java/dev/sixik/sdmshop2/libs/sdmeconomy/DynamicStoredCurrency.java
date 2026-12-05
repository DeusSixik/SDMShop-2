package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class DynamicStoredCurrency extends BasicCoinCurrency {

    protected ResourceLocation id;

    public DynamicStoredCurrency(ResourceLocation id) {
        this.id = id;
    }

    /**
     * Неизвестная валюта отображается своим ID, а не именем {@code sdm:coin}, унаследованным от {@link BasicCoinCurrency}.
     */
    @Override
    public Component getDisplayName() {
        return Component.literal(id == null ? "" : id.toString());
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    public DynamicStoredCurrency setId(ResourceLocation id) {
        this.id = id;
        return this;
    }
}
