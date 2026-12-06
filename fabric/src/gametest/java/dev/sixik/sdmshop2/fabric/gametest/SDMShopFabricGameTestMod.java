package dev.sixik.sdmshop2.fabric.gametest;

import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.fabricmc.api.ModInitializer;
//? if >=26.1 {
/*import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Тестовый мод {@code sdmshop2_gametest} для Fabric. С 26.1 тест — это функция в реестре
 * {@code test_function} плюс JSON {@code test_instance} из ресурсов; до 26.1 тесты отдаёт
 * генератор в {@link SDMShopFabricGameTests}.
 */
public final class SDMShopFabricGameTestMod implements ModInitializer {

    @Override
    public void onInitialize() {
        SDMShopGameTests.bootstrap();
        //? if >=26.1 {
        /*SDMShopGameTests.tests().forEach((name, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION,
                ResourceLocation.tryBuild(SDMShopGameTests.NAMESPACE, name), test));
        *///?}
    }
}
