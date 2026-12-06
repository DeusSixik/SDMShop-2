package dev.sixik.sdmshop2.utils;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;

/**
 * Текущие реестры для сериализации, которой нужен доступ к data-driven реестрам (предметы с 1.20.5).
 * Сервер запоминается по событиям платформы, на клиенте используются реестры текущего мира.
 */
public final class RegistryContext {

    private static volatile MinecraftServer server;

    static {
        PlatformEvents.onServerAboutToStart(value -> server = value);
        PlatformEvents.onServerStopped(value -> {
            if (server == value) server = null;
        });
    }

    private RegistryContext() {
    }

    /** Регистрирует слушателей событий (вызывается при инициализации мода). */
    public static void init() {
    }

    public static MinecraftServer server() {
        return server;
    }

    /** Реестры клиентского мира или {@code null} (нет мира или не клиент). */
    public static RegistryAccess client() {
        if (!PlatformHooks.get().isPhysicalClient()) return null;
        try {
            return Client.registries();
        } catch (LinkageError error) {
            return null;
        }
    }

    private static final class Client {
        private static RegistryAccess registries() {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return level == null ? null : level.registryAccess();
        }
    }
}
