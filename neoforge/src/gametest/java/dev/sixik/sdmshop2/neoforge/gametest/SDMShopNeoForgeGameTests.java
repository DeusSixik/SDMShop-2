package dev.sixik.sdmshop2.neoforge.gametest;

//? if <26.1 {
import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;

import java.util.Collection;

/** До 26.1 NeoForge находит тесты по {@link GameTestHolder}; namespace совпадает с тестовым модом. */
@GameTestHolder(SDMShopGameTests.NAMESPACE)
//?}
public final class SDMShopNeoForgeGameTests {

    //? if <26.1 {
    @GameTestGenerator
    public static Collection<TestFunction> generate() {
        return SDMShopGameTests.testFunctions();
    }
    //?}
}
