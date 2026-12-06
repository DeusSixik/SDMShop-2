package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopTable;
import net.minecraft.server.MinecraftServer;

/**
 * Магазины загружены с диска (при старте сервера и при перезагрузке магазинов).
 */
public final class ShopLoadContext {

    private final MinecraftServer server;
    private final ShopTable table;

    public ShopLoadContext(MinecraftServer server, ShopTable table) {
        this.server = server;
        this.table = table;
    }

    public MinecraftServer getServer() {
        return server;
    }

    /** Хранилище всех магазинов. */
    public ShopTable getShops() {
        return table;
    }
}
