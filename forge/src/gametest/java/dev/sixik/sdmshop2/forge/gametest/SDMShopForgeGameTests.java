package dev.sixik.sdmshop2.forge.gametest;

//? if <26.1 {
import dev.sixik.sdmshop2.gametest.SDMShopGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.Collection;

/** До 26.1 Forge находит тесты по {@link GameTestHolder}; namespace совпадает с тестовым модом. */
@GameTestHolder(SDMShopGameTests.NAMESPACE)
//?}
public final class SDMShopForgeGameTests {

    //? if <26.1 {
    @GameTestGenerator
    public static Collection<TestFunction> generate() {
        return SDMShopGameTests.testFunctions();
    }
    //?}
}
