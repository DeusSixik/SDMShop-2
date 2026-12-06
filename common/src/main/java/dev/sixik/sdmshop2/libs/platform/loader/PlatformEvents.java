package dev.sixik.sdmshop2.libs.platform.loader;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Игровые события, которых нет в SDM-Advanced-Library (или есть с другим моментом срабатывания).
 * <p>
 * Модуль лоадера подписывается на свои нативные события и вызывает {@code fire*}; общий код
 * регистрирует слушателей через {@code on*}. Моменты срабатывания совпадают с Architectury:
 * <ul>
 *     <li>{@link #onServerAboutToStart} — до загрузки миров (Architectury {@code SERVER_BEFORE_START});</li>
 *     <li>{@link #onServerStopped} — после отключения игроков и сохранения
 *     (Architectury {@code SERVER_STOPPED}); поэтому {@link #onPlayerQuit} всех игроков приходит раньше;</li>
 *     <li>{@link #onPlayerJoin}/{@link #onPlayerQuit} — вход/выход игрока на сервере;</li>
 *     <li>{@link #onClientTickEnd} — конец клиентского тика (Architectury {@code CLIENT_POST}).</li>
 * </ul>
 * Исключение слушателя пишется в лог и не прерывает остальных слушателей и операцию Minecraft.
 */
public final class PlatformEvents {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlatformEvents.class);

    private static final List<Consumer<MinecraftServer>> SERVER_ABOUT_TO_START = new CopyOnWriteArrayList<>();
    private static final List<Consumer<MinecraftServer>> SERVER_STOPPED = new CopyOnWriteArrayList<>();
    private static final List<Consumer<ServerPlayer>> PLAYER_JOIN = new CopyOnWriteArrayList<>();
    private static final List<Consumer<ServerPlayer>> PLAYER_QUIT = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Minecraft>> CLIENT_TICK_END = new CopyOnWriteArrayList<>();

    private PlatformEvents() {
    }

    public static void onServerAboutToStart(Consumer<MinecraftServer> listener) {
        SERVER_ABOUT_TO_START.add(listener);
    }

    public static void onServerStopped(Consumer<MinecraftServer> listener) {
        SERVER_STOPPED.add(listener);
    }

    public static void onPlayerJoin(Consumer<ServerPlayer> listener) {
        PLAYER_JOIN.add(listener);
    }

    public static void onPlayerQuit(Consumer<ServerPlayer> listener) {
        PLAYER_QUIT.add(listener);
    }

    /**
     * Только для клиентского кода.
     */
    public static void onClientTickEnd(Consumer<Minecraft> listener) {
        CLIENT_TICK_END.add(listener);
    }

    public static void fireServerAboutToStart(MinecraftServer server) {
        fire(SERVER_ABOUT_TO_START, server, "server about to start");
    }

    public static void fireServerStopped(MinecraftServer server) {
        fire(SERVER_STOPPED, server, "server stopped");
    }

    public static void firePlayerJoin(ServerPlayer player) {
        fire(PLAYER_JOIN, player, "player join");
    }

    public static void firePlayerQuit(ServerPlayer player) {
        fire(PLAYER_QUIT, player, "player quit");
    }

    public static void fireClientTickEnd(Minecraft minecraft) {
        fire(CLIENT_TICK_END, minecraft, "client tick end");
    }

    private static <T> void fire(List<Consumer<T>> listeners, T value, String name) {
        for (Consumer<T> listener : listeners) {
            try {
                listener.accept(value);
            } catch (RuntimeException exception) {
                LOGGER.error("Listener of '{}' failed", name, exception);
            }
        }
    }
}
