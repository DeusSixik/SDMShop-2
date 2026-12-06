package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import dev.sixik.sdmshop2.SDMShop2;

public final class SDMEconomyIntegrations {

    private SDMEconomyIntegrations() {
    }

    public static void init() {
        if (PlatformHooks.get().isModLoaded("ftbquests")) {
            initFTBQuests();
        }
    }

    private static void initFTBQuests() {
        try {
            Class.forName("dev.sixik.sdmshop2.libs.sdmeconomy.integration.ftbquests.SDMEconomyFTBQuestsIntegration")
                    .getMethod("init")
                    .invoke(null);
        } catch (ReflectiveOperationException | LinkageError exception) {
            SDMShop2.LOGGER.error("Failed to load FTB Quests integration for SDM Economy", exception);
        }
    }
}
