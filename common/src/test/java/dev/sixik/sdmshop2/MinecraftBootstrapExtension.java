package dev.sixik.sdmshop2;

import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Глобальное расширение JUnit (автообнаружение через junit-platform.properties):
 * загружает реестры Minecraft до любого теста, чтобы тесты UI, создающие {@code ItemStack},
 * не зависели от порядка запуска.
 */
public final class MinecraftBootstrapExtension implements BeforeAllCallback {
    @Override
    public void beforeAll(ExtensionContext context) {
        EconomyTestSupport.bootstrap();
    }
}
