package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.TestItems;
import dev.sixik.sdmshop2.utils.Ids;
import com.google.gson.JsonObject;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

class CodecCurrencyTypeTest {

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    /** Простая внешняя валюта с двумя полями для проверки builder-а. */
    static final class FakeCurrency implements IExternalCurrency {
        static final CodecCurrencyType<FakeCurrency> TYPE = CodecCurrencyType
                .builder(FakeCurrency.class, Ids.of("sdm_test", "fake"))
                .field("rate", FieldCodecs.BIG_DECIMAL, c -> c.rate, BigDecimal.ONE)
                .field("label", FieldCodecs.STRING, c -> c.label, "default")
                .build((id, values) -> new FakeCurrency(id, values.get(0), values.get(1)));

        final ResourceLocation id;
        final BigDecimal rate;
        final String label;

        FakeCurrency(ResourceLocation id, BigDecimal rate, String label) {
            this.id = id;
            this.rate = rate;
            this.label = label;
        }

        @Override public boolean withdraw(ServerPlayer player, BigDecimal amount, boolean simulate) { return false; }
        @Override public boolean deposit(ServerPlayer player, BigDecimal amount, boolean simulate) { return false; }
        @Override public BigDecimal getBalance(Player player) { return BigDecimal.ZERO; }
        @Override public ICurrencyType<? extends IExternalCurrency> getType() { return TYPE; }
        @Override public ResourceLocation getId() { return id; }
        @Override public Component getDisplayName() { return Component.literal(label); }
        @Override public String format(BigDecimal decimal) { return decimal.toPlainString(); }
        @Override public int getColor() { return 0; }
    }

    @Test
    void serializeWritesFlatJsonWithType() {
        JsonObject json = FakeCurrency.TYPE.serialize(new FakeCurrency(id("f"), new BigDecimal("2.50"), "Fake"));

        assertEquals("sdm_test:fake", json.get("type").getAsString());
        assertEquals("2.50", json.get("rate").getAsString());
        assertEquals("Fake", json.get("label").getAsString());
        assertEquals(3, json.size());
    }

    @Test
    void jsonRoundTripPreservesAllFields() {
        FakeCurrency source = new FakeCurrency(id("f"), new BigDecimal("0.000000001"), "Fake");
        FakeCurrency restored = FakeCurrency.TYPE.deserialize(id("f2"), FakeCurrency.TYPE.serialize(source));

        assertEquals(id("f2"), restored.getId(), "ID берётся из аргумента, а не из JSON");
        assertEquals(new BigDecimal("0.000000001"), restored.rate);
        assertEquals("Fake", restored.label);
    }

    @Test
    void missingFieldsUseDefaults() {
        FakeCurrency restored = FakeCurrency.TYPE.deserialize(id("f"), new JsonObject());

        assertEquals(BigDecimal.ONE, restored.rate);
        assertEquals("default", restored.label);
    }

    @Test
    void nbtRoundTripGoesThroughJson() {
        FakeCurrency source = new FakeCurrency(id("f"), new BigDecimal("12345678901234567890.5"), "Ünïcödé");
        Tag tag = FakeCurrency.TYPE.serializeNbt(source);
        assertInstanceOf(CompoundTag.class, tag);

        FakeCurrency restored = FakeCurrency.TYPE.deserializeNbt(id("f"), tag);
        assertEquals(new BigDecimal("12345678901234567890.5"), restored.rate);
        assertEquals("Ünïcödé", restored.label);
    }

    @Test
    void builderWithoutFieldsFails() {
        CodecCurrencyType.Builder<FakeCurrency> builder = CodecCurrencyType.builder(FakeCurrency.class, id("empty"));
        assertThrows(IllegalStateException.class, () -> builder.build((id, values) -> null));
    }

    @Test
    void builderValidatesArguments() {
        assertThrows(NullPointerException.class, () -> CodecCurrencyType.builder(null, id("x")));
        assertThrows(NullPointerException.class, () -> CodecCurrencyType.builder(FakeCurrency.class, null));
        assertThrows(NullPointerException.class, () -> CodecCurrencyType.builder(FakeCurrency.class, id("x"))
                .field(null, FieldCodecs.STRING, c -> "", ""));
    }

    @Test
    void singleFieldConstructorWorks() {
        CodecCurrencyType<FakeCurrency> type = new CodecCurrencyType<>(
                FakeCurrency.class, id("single"), "label", FieldCodecs.STRING,
                c -> c.label, (id, label) -> new FakeCurrency(id, BigDecimal.ZERO, label), "none");

        assertSame(FakeCurrency.class, type.getOwnerClass());
        assertEquals("Hi", type.deserialize(id("s"), type.serialize(new FakeCurrency(id("s"), BigDecimal.ZERO, "Hi"))).label);
        assertEquals("none", type.deserialize(id("s"), new JsonObject()).label);
    }

    @Test
    void serializeTypeAddsSdmNamespaceWhenMissing() {
        JsonObject json = new JsonObject();
        FakeCurrency.TYPE.serializeType(json, "plain");
        assertEquals("sdm:plain", json.get("type").getAsString());

        FakeCurrency.TYPE.serializeType(json, "mod:typed");
        assertEquals("mod:typed", json.get("type").getAsString());
    }

    @Test
    void itemCurrencyTypeRoundTripsItemWithNbt() {
        ItemStack stack = new ItemStack(Items.GOLD_NUGGET);
        CompoundTag tag = new CompoundTag();
        tag.putInt("tier", 3);
        TestItems.withData(stack, tag);
        ExternalItemCurrency currency = new ExternalItemCurrency(id("nugget"), stack);

        @SuppressWarnings("unchecked")
        ICurrencyType<ExternalItemCurrency> type = (ICurrencyType<ExternalItemCurrency>) currency.getType();
        ExternalItemCurrency fromJson = type.deserialize(id("nugget"), type.serialize(currency));
        ExternalItemCurrency fromNbt = type.deserializeNbt(id("nugget"), type.serializeNbt(currency));

        assertTrue(TestItems.sameItemSameData(stack, fromJson.getItemType()));
        assertTrue(TestItems.sameItemSameData(stack, fromNbt.getItemType()));
    }

    @Test
    void itemCurrencyTypeRejectsEmptyOrUnknownItem() {
        JsonObject unknown = new JsonObject();
        unknown.addProperty("item", "sdm_test:no_such_item");
        assertThrows(IllegalArgumentException.class, () -> ExternalItemCurrency.TYPE.deserialize(id("x"), unknown));
        assertThrows(IllegalArgumentException.class, () -> ExternalItemCurrency.TYPE.deserialize(id("x"), new JsonObject()));
    }
}
