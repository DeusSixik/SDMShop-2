package dev.sixik.sdmshop2.forge.gametest;

import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
//? if >=26.1 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.RegisterEvent;
*///?}

/**
 * Тестовый мод {@code sdmshop2_gametest} для Forge. С 26.1 тест — это функция в реестре
 * {@code test_function} плюс JSON {@code test_instance} из ресурсов; до 26.1 тесты отдаёт
 * генератор в {@link SDMShopForgeGameTests}.
 */
@Mod(SDMShopGameTests.NAMESPACE)
public final class SDMShopForgeGameTestMod {

    public SDMShopForgeGameTestMod(FMLJavaModLoadingContext context) {
        SDMShopGameTests.bootstrap();
        //? if >=26.1 {
        /*RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> event.register(Registries.TEST_FUNCTION, helper ->
                SDMShopGameTests.tests().forEach((name, test) ->
                        helper.register(ResourceLocation.tryBuild(SDMShopGameTests.NAMESPACE, name), test))));
        *///?}
    }
}
