package dev.sixik.sdmshop2.forge;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

/** {@link PlatformHooks} для Forge. */
public final class ForgePlatformHooks implements PlatformHooks {

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        //? if >=26.1 {
        /*return ModList.isLoaded(modId);
        *///?} else {
        return ModList.get().isLoaded(modId);
        //?}
    }

    @Override
    public boolean isPhysicalClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.production;
    }
}
