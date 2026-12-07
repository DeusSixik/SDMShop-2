package dev.sixik.sdmshop2.libs.shop.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sixik.sdmal.api.content.annotations.RegisterContent;
import net.minecraft.client.KeyMapping;

/**
 * Клавиша открытия магазина. Регистрирует SDM-Advanced-Library (замена Architectury {@code KeyMappingRegistry}).
 */
@RegisterContent(id = "sdmshop2:open_shop")
public final class OpenShopKeyMapping extends KeyMapping {

    //? if >=1.21.9 {
    /*public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sdmshop2", "sdmshop2"));
    *///?} else {
    public static final String CATEGORY = "key.categories.sdmshop2";
    //?}

    public OpenShopKeyMapping() {
        //? if >=26.3 {
        /*super("key.sdmshop2.open_shop", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY);
         *///?} else {
        super("key.sdmshop2.open_shop", InputConstants.Type.KEYSYM, InputConstants.KEY_B, CATEGORY);
        //?}
    }
}
