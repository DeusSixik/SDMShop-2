package dev.sixik.sdmshop2.libs.platform;

import dev.sixik.sdmal.api.network.Packet;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;

/**
 * Отправка пакетов SDMAL с сервера игрокам, у которых может не быть мода.
 * <p>
 * SDMAL бросает исключение, если у клиента нет канала SDMAL (ванильный клиент на Fabric, игрок без мода,
 * тестовый mock-игрок): на Fabric — {@link IllegalStateException}, на NeoForge/Forge —
 * {@link UnsupportedOperationException}. При рассылке списку одно такое исключение прерывает отправку
 * всем следующим игрокам, поэтому здесь каждый игрок обрабатывается отдельно, а игроки без канала пропускаются.
 */
public final class PlatformNetwork {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlatformNetwork.class);

    private PlatformNetwork() {}

    /**
     * Отправляет пакет игроку, если его клиент принимает пакеты SDMAL.
     *
     * @param packet пакет сервер → клиент.
     * @param player получатель.
     * @return {@code true}, если пакет отправлен; {@code false}, если у клиента нет канала SDMAL.
     */
    public static boolean trySend(Packet packet, ServerPlayer player) {
        try {
            packet.send(player);
            return true;
        } catch (IllegalStateException | UnsupportedOperationException noChannel) {
            LOGGER.debug(
                    "Skipped {} for {}: client cannot receive SDMAL packets ({})",
                    packet.getClass().getSimpleName(),
                    player.getScoreboardName(),
                    noChannel.getMessage());
            return false;
        }
    }

    /**
     * Отправляет пакет каждому игроку из списка; игроки без канала SDMAL не мешают остальным.
     *
     * @param packet пакет сервер → клиент.
     * @param players получатели.
     */
    public static void trySend(Packet packet, Collection<? extends ServerPlayer> players) {
        for (ServerPlayer player : players) {
            trySend(packet, player);
        }
    }
}
