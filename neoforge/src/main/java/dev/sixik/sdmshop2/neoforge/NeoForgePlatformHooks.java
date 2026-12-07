package dev.sixik.sdmshop2.neoforge;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;

/** {@link PlatformHooks} для NeoForge. */
public final class NeoForgePlatformHooks implements PlatformHooks {

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isPhysicalClient() {
        //? if >=26.1 {
        /*return FMLEnvironment.getDist().isClient();
        *///?} else {
        return FMLEnvironment.dist.isClient();
        //?}
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        //? if >=26.1 {
        /*return !FMLEnvironment.isProduction();
        *///?} else {
        return !FMLEnvironment.production;
        //?}
    }
}
