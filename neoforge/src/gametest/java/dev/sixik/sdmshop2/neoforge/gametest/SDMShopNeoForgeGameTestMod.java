package dev.sixik.sdmshop2.neoforge.gametest;

import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
//? if >=26.1 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?}

/**
 * Тестовый мод {@code sdmshop2_gametest} для NeoForge. С 26.1 тест — это функция в реестре
 * {@code test_function} плюс JSON {@code test_instance} из ресурсов; до 26.1 тесты отдаёт
 * генератор в {@link SDMShopNeoForgeGameTests}.
 */
@Mod(SDMShopGameTests.NAMESPACE)
public final class SDMShopNeoForgeGameTestMod {

    public SDMShopNeoForgeGameTestMod(IEventBus modBus) {
        SDMShopGameTests.bootstrap();
        //? if >=26.1 {
        /*modBus.addListener((RegisterEvent event) -> event.register(Registries.TEST_FUNCTION, helper ->
                SDMShopGameTests.tests().forEach((name, test) ->
                        helper.register(ResourceLocation.tryBuild(SDMShopGameTests.NAMESPACE, name), test))));
        *///?}
    }
}
