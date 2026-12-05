package dev.sixik.sdmshop2.libs.sdmeconomy.network;

import com.mojang.authlib.GameProfile;
import dev.sixik.sdmshop2.libs.sdmeconomy.BankAccount;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.network.packets.SendDynamicCurrencyS2C;
import dev.sixik.sdmshop2.libs.sdmeconomy.network.packets.SendPlayerAccountS2C;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.UUID;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Проверяет запись/чтение пакетов экономики через {@link FriendlyByteBuf}.
 * {@code handle()} не тестируется: он обращается к клиентскому UI (ShopScreenController).
 */
class EconomyPacketsTest {

    @TempDir
    Path tempDir;

    private RegistrySnapshot snapshot;
    private SDMEconomyService previousService;

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    @BeforeEach
    void setUp() {
        snapshot = EconomyTestSupport.snapshot();
        previousService = SDMEconomyService.getInstance();
        EconomyTestSupport.isolateCurrencies(tempDir);
        SDMEconomyCurrencyRegistry.registerType(new ResourceLocation("minecraft", "item"), ExternalItemCurrency.TYPE);
    }

    @AfterEach
    void tearDown() {
        SDMEconomyService.init(previousService);
        snapshot.restore();
    }

    private static FriendlyByteBuf transmit(java.util.function.Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        writer.accept(buf);
        return buf;
    }

    private static CompoundTag nbtOf(Object packet, String field) throws Exception {
        Field f = packet.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return (CompoundTag) f.get(packet);
    }

    @Test
    void playerAccountPacketRoundTripsBalances() throws Exception {
        UUID owner = UUID.randomUUID();
        BankAccount account = new BankAccount(owner);
        TestStoredCurrency gold = new TestStoredCurrency("gold");
        account.setBalance(gold, new BigDecimal("98765432109876543210.0123456789"));

        SDMEconomyService service = Mockito.mock(SDMEconomyService.class);
        Mockito.when(service.getAccount(owner)).thenReturn(account);
        SDMEconomyService.init(service);
        ServerPlayer player = Mockito.mock(ServerPlayer.class);
        Mockito.when(player.getGameProfile()).thenReturn(new GameProfile(owner, "tester"));

        SendPlayerAccountS2C outgoing = new SendPlayerAccountS2C(player);
        FriendlyByteBuf buf = transmit(outgoing::write);
        SendPlayerAccountS2C incoming = new SendPlayerAccountS2C(buf);

        BankAccount client = new BankAccount(UUID.randomUUID());
        client.deserializeNbt(nbtOf(incoming, "accountNbt"));
        assertEquals(new BigDecimal("98765432109876543210.0123456789"), client.getBalance(gold));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void dynamicCurrencyPacketRoundTripsRegistry() throws Exception {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(new ExternalItemCurrency(id("gems"), new ItemStack(Items.DIAMOND)));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Жетоны", "Ж"));

        SendDynamicCurrencyS2C outgoing = new SendDynamicCurrencyS2C();
        SendDynamicCurrencyS2C incoming = new SendDynamicCurrencyS2C(transmit(outgoing::write));
        CompoundTag nbt = nbtOf(incoming, "nbt");

        assertEquals(Items.DIAMOND, ((ExternalItemCurrency) SDMEconomyCurrencyRegistry.deserializeCurrencies(nbt).get(id("gems"))).getItemType().getItem());
        SimpleTextCurrency tokens = (SimpleTextCurrency) SDMEconomyCurrencyRegistry.deserializeStoredCurrencies(nbt).get(id("tokens"));
        assertEquals("Жетоны", tokens.getDisplayNameValue());
        assertEquals("Ж", tokens.getIconText());
    }
}
