package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.TestItems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.CurrencyIcon;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

class CurrencyDraftTest {

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    private static FriendlyByteBuf buffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    private static ItemStack namedDiamonds() {
        ItemStack stack = new ItemStack(Items.DIAMOND, 12);
        CompoundTag tag = new CompoundTag();
        tag.putString("marker", "gem");
        TestItems.withData(stack, tag);
        return stack;
    }

    // ---- нормализация ----

    @Test
    void constructorNormalizesNullsAndBlanks() {
        CurrencyDraft draft = new CurrencyDraft(id("x"), null, "   ", null, null);

        assertEquals(CurrencyDraft.Kind.TEXT, draft.kind());
        assertEquals("sdm_test:x", draft.displayName());
        assertEquals("$", draft.iconText());
        assertTrue(draft.itemStack().isEmpty());
        assertNull(draft.iconTexture());
    }

    @Test
    void constructorTrimsAndCopiesItemWithCountOne() {
        ItemStack source = namedDiamonds();
        CurrencyDraft draft = new CurrencyDraft(id("x"), CurrencyDraft.Kind.ITEM, "  Gems ", " G ", source);

        assertEquals("Gems", draft.displayName());
        assertEquals("G", draft.iconText());
        assertEquals(1, draft.itemStack().getCount());
        assertNotSame(source, draft.itemStack());
        assertEquals(12, source.getCount(), "исходный стек не меняется");
    }

    @Test
    void nullIdIsRejected() {
        assertThrows(NullPointerException.class, () -> CurrencyDraft.text(null, "a", "b"));
        assertThrows(NullPointerException.class, () -> CurrencyDraft.delete(null));
    }

    @Test
    void factoriesProduceExpectedKinds() {
        assertEquals(CurrencyDraft.Kind.TEXT, CurrencyDraft.text(id("t"), "T", "t").kind());
        assertEquals(CurrencyDraft.Kind.ITEM, CurrencyDraft.item(id("i"), namedDiamonds()).kind());
        assertEquals(CurrencyDraft.Kind.TEXTURE, CurrencyDraft.texture(id("x"), "X", id("tex.png")).kind());
        CurrencyDraft delete = CurrencyDraft.delete(id("d"));
        assertEquals(CurrencyDraft.Kind.DELETE, delete.kind());
        assertEquals("sdm_test:d", delete.displayName());
    }

    @Test
    void itemFactoryUsesHoverNameAndTolleratesNullStack() {
        CurrencyDraft draft = CurrencyDraft.item(id("i"), namedDiamonds());
        assertFalse(draft.displayName().isBlank());
        assertEquals(Items.DIAMOND, draft.itemStack().getItem());

        CurrencyDraft empty = CurrencyDraft.item(id("e"), null);
        assertTrue(empty.itemStack().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"text", "TEXT", "Item", "texture", "delete"})
    void kindFromNameIsCaseInsensitive(String name) {
        assertEquals(name.toUpperCase(java.util.Locale.ROOT), CurrencyDraft.Kind.fromName(name).name());
    }

    @Test
    void kindFromUnknownNameFallsBackToText() {
        assertEquals(CurrencyDraft.Kind.TEXT, CurrencyDraft.Kind.fromName(null));
        assertEquals(CurrencyDraft.Kind.TEXT, CurrencyDraft.Kind.fromName("bogus"));
    }

    // ---- конвертация в валюты ----

    @Test
    void toCurrencyPicksImplementationByKind() {
        ICurrency text = CurrencyDraft.text(id("t"), "Tokens", "T").toCurrency();
        SimpleTextCurrency textCurrency = assertInstanceOf(SimpleTextCurrency.class, text);
        assertEquals("Tokens", textCurrency.getDisplayNameValue());
        assertEquals("T", textCurrency.getIconText());

        ICurrency texture = CurrencyDraft.texture(id("x"), "Tex", id("icons/x.png")).toCurrency();
        assertEquals(new CurrencyIcon(IconType.TEXTURE, id("icons/x.png")), texture.getIcon());

        ICurrency item = CurrencyDraft.item(id("i"), namedDiamonds()).toCurrency();
        ExternalItemCurrency itemCurrency = assertInstanceOf(ExternalItemCurrency.class, item);
        assertEquals(Items.DIAMOND, itemCurrency.getItemType().getItem());
        assertEquals(id("i"), itemCurrency.getId());
    }

    @Test
    void fromCurrencyRoundTripsKnownImplementations() {
        CurrencyDraft text = CurrencyDraft.text(id("t"), "Tokens", "T");
        assertEquals(text, CurrencyDraft.fromCurrency(text.toCurrency()));

        CurrencyDraft texture = CurrencyDraft.texture(id("x"), "Tex", id("icons/x.png"));
        assertEquals(texture, CurrencyDraft.fromCurrency(texture.toCurrency()));

        CurrencyDraft item = CurrencyDraft.fromCurrency(new ExternalItemCurrency(id("i"), namedDiamonds()));
        assertEquals(CurrencyDraft.Kind.ITEM, item.kind());
        assertTrue(TestItems.sameItemSameData(namedDiamonds(), item.itemStack()));
    }

    @Test
    void fromCurrencyHandlesForeignImplementationsByIcon() {
        assertNull(CurrencyDraft.fromCurrency(null));

        CurrencyDraft coin = CurrencyDraft.fromCurrency(BasicCoinCurrency.CURRENCY);
        assertEquals(CurrencyDraft.Kind.TEXT, coin.kind());
        assertEquals("◎", coin.iconText());

        CurrencyDraft custom = CurrencyDraft.fromCurrency(new TestStoredCurrency("custom"));
        assertEquals("T", custom.iconText());
        assertEquals("Test custom", custom.displayName());

        assertEquals(CurrencyDraft.Kind.ITEM,
                CurrencyDraft.fromCurrency(withIcon(new CurrencyIcon(IconType.ITEM, Items.EMERALD))).kind());
        assertEquals(CurrencyDraft.Kind.TEXTURE,
                CurrencyDraft.fromCurrency(withIcon(new CurrencyIcon(IconType.TEXTURE, "minecraft:textures/x.png"))).kind());
        CurrencyDraft plainTextureString = CurrencyDraft.fromCurrency(withIcon(new CurrencyIcon(IconType.TEXTURE, "€")));
        assertEquals(CurrencyDraft.Kind.TEXT, plainTextureString.kind());
        assertEquals("€", plainTextureString.iconText());
        assertEquals("$", CurrencyDraft.fromCurrency(withIcon(CurrencyIcon.EMPTY)).iconText());
        assertEquals("$", CurrencyDraft.fromCurrency(withIcon(null)).iconText());
    }

    // ---- JSON ----

    @Test
    void jsonRoundTripForEveryKind() {
        List<CurrencyDraft> drafts = List.of(
                CurrencyDraft.text(id("t"), "Рубли", "₽"),
                CurrencyDraft.item(id("i"), namedDiamonds()),
                CurrencyDraft.texture(id("x"), "Tex", id("icons/x.png")),
                CurrencyDraft.delete(id("d"))
        );

        for (CurrencyDraft draft : drafts) {
            JsonObject json = JsonParser.parseString(draft.toJson().toString()).getAsJsonObject();
            CurrencyDraft restored = CurrencyDraft.fromJson(json);
            assertNotNull(restored, draft.kind().name());
            assertEquals(draft.id(), restored.id());
            assertEquals(draft.kind(), restored.kind());
            assertEquals(draft.displayName(), restored.displayName());
            assertEquals(draft.iconText(), restored.iconText());
            assertEquals(draft.iconTexture(), restored.iconTexture());
            assertTrue(ItemStack.matches(draft.itemStack(), restored.itemStack()), draft.kind().name());
        }
    }

    @Test
    void fromJsonRejectsGarbage() {
        assertNull(CurrencyDraft.fromJson(null));
        assertNull(CurrencyDraft.fromJson(com.google.gson.JsonNull.INSTANCE));
        assertNull(CurrencyDraft.fromJson(new JsonPrimitive("x")));
        assertNull(CurrencyDraft.fromJson(new JsonObject()));

        JsonObject badId = new JsonObject();
        badId.addProperty("id", "Bad Id!");
        assertNull(CurrencyDraft.fromJson(badId));

        JsonObject nested = new JsonObject();
        nested.add("id", new JsonObject());
        assertNull(CurrencyDraft.fromJson(nested), "исключения парсинга превращаются в null");
    }

    @Test
    void fromJsonAppliesDefaults() {
        JsonObject json = new JsonObject();
        json.addProperty("id", "sdm_test:minimal");

        CurrencyDraft draft = CurrencyDraft.fromJson(json);
        assertEquals(CurrencyDraft.Kind.TEXT, draft.kind());
        assertEquals("sdm_test:minimal", draft.displayName());
        assertEquals("$", draft.iconText());
    }

    // ---- сеть ----

    @Test
    void networkRoundTripForEveryKind() {
        List<CurrencyDraft> drafts = List.of(
                CurrencyDraft.text(id("t"), "Рубли", "₽"),
                CurrencyDraft.item(id("i"), namedDiamonds()),
                CurrencyDraft.texture(id("x"), "Tex", id("icons/x.png")),
                CurrencyDraft.delete(id("d"))
        );

        FriendlyByteBuf buf = buffer();
        CurrencyDraft.writeList(buf, drafts);
        List<CurrencyDraft> restored = CurrencyDraft.readList(buf);

        assertEquals(0, buf.readableBytes());
        assertEquals(drafts.size(), restored.size());
        for (int i = 0; i < drafts.size(); i++) {
            CurrencyDraft expected = drafts.get(i);
            CurrencyDraft actual = restored.get(i);
            assertEquals(expected.id(), actual.id());
            assertEquals(expected.kind(), actual.kind());
            assertEquals(expected.displayName(), actual.displayName());
            assertEquals(expected.iconText(), actual.iconText());
            assertEquals(expected.iconTexture(), actual.iconTexture());
            assertTrue(ItemStack.matches(expected.itemStack(), actual.itemStack()));
        }
    }

    @Test
    void writeListTreatsNullAsEmpty() {
        FriendlyByteBuf buf = buffer();
        CurrencyDraft.writeList(buf, null);
        assertTrue(CurrencyDraft.readList(buf).isEmpty());
    }

    /**
     * Регрессия: размер списка из пакета шёл прямо в new ArrayList(size) —
     * отрицательное значение давало IllegalArgumentException без понятного текста,
     * а огромное (2^31-1) вызывало OutOfMemoryError на сервере.
     */
    @Test
    void readListRejectsHostileSizes() {
        FriendlyByteBuf huge = buffer();
        huge.writeVarInt(Integer.MAX_VALUE);
        IllegalArgumentException tooBig = assertThrows(IllegalArgumentException.class, () -> CurrencyDraft.readList(huge));
        assertTrue(tooBig.getMessage().contains("exceeds"));

        FriendlyByteBuf negative = buffer();
        negative.writeVarInt(-5);
        assertThrows(IllegalArgumentException.class, () -> CurrencyDraft.readList(negative));
    }

    @Test
    void readListHandlesManyDrafts() {
        List<CurrencyDraft> drafts = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            drafts.add(CurrencyDraft.text(id("c" + i), "C" + i, "c"));
        }
        FriendlyByteBuf buf = buffer();
        CurrencyDraft.writeList(buf, drafts);

        assertEquals(drafts, CurrencyDraft.readList(buf));
    }

    private static ICurrency withIcon(CurrencyIcon icon) {
        return new ICurrency() {
            @Override
            public ResourceLocation getId() {
                return id("foreign");
            }

            @Override
            public Component getDisplayName() {
                return Component.literal("Foreign");
            }

            @Override
            public String format(BigDecimal decimal) {
                return decimal.toPlainString();
            }

            @Override
            public int getColor() {
                return 0;
            }

            @Override
            public CurrencyIcon getIcon() {
                return icon;
            }
        };
    }
}
