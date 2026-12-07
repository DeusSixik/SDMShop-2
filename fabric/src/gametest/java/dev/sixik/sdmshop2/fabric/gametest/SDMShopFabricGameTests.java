package dev.sixik.sdmshop2.fabric.gametest;

//? if <26.1 {
import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

import java.util.Collection;
//?}

/**
 * Точка входа {@code fabric-gametest}. До 26.1 отдаёт тесты генератором; с 26.1 пуста —
 * тесты регистрирует {@link SDMShopFabricGameTestMod}.
 */
public final class SDMShopFabricGameTests {

    //? if <26.1 {
    @GameTestGenerator
    public Collection<TestFunction> generate() {
        return SDMShopGameTests.testFunctions();
    }
    //?}
}
