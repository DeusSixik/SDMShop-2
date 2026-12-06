package dev.sixik.sdmshop2.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sixik.unigui.api.screen.UniScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class ShopClientUtils {
    private ShopClientUtils() { }
    public static Component getTranslation(String key) { return getTranslation(key, key); }
    public static Component getTranslation(String key, String fallback) {
        return McCompat.hasTranslation(key) ? Component.translatable(key) : Component.literal(fallback);
    }
    public static void openUniGuiScreen(UniScreen screen) {
        if (screen == null) throw new IllegalArgumentException("screen cannot be null");
        net.minecraft.client.Minecraft.getInstance().execute(screen::openGui);
    }
}
