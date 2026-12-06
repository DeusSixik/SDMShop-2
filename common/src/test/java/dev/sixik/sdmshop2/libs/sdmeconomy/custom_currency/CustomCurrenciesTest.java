package dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency;

import dev.sixik.sdmshop2.TestItems;
import dev.sixik.sdmshop2.libs.sdmeconomy.DynamicStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.CurrencyIcon;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

class CustomCurrenciesTest {

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    // ---- BasicCoinCurrency ----

    @Test
    void basicCoinDefaults() {
        BasicCoinCurrency coin = BasicCoinCurrency.CURRENCY;
        assertEquals(BasicCoinCurrency.ID, coin.getId());
        assertEquals(BigDecimal.ZERO, coin.getDefaultBalance());
        assertEquals(new CurrencyIcon(IconType.TEXT, "◎"), coin.getIcon());
    }

    /**
     * Регрессия: format() шёл через doubleValue() — большие суммы превращались
     * в "1.2345678901234567E19", дробные теряли знаки.
     */
    @ParameterizedTest
    @CsvSource({
            "12345678901234567890.12, 12345678901234567890.12",
            "0.10, 0.1",
            "5, 5",
            "5.000, 5",
            "-3.50, -3.5",
            "1E+3, 1000",
            "0.0000001, 0.0000001"
    })
    void basicCoinFormatIsExactAndPlain(String input, String expected) {
        assertEquals(expected, BasicCoinCurrency.CURRENCY.format(new BigDecimal(input)));
    }

    @Test
    void basicCoinFormatHandlesNull() {
        assertEquals("0", BasicCoinCurrency.CURRENCY.format(null));
    }

    // ---- DynamicStoredCurrency ----

    @Test
    void dynamicCurrencyUsesOwnIdAndIsMutable() {
        DynamicStoredCurrency dynamic = new DynamicStoredCurrency(id("a"));
        assertEquals(id("a"), dynamic.getId());
        assertSame(dynamic, dynamic.setId(id("b")));
        assertEquals(id("b"), dynamic.getId());
        assertEquals(BigDecimal.ZERO, dynamic.getDefaultBalance());
    }

    /**
     * Регрессия: DynamicStoredCurrency наследовал имя sdm:coin, и любая незарегистрированная
     * валюта показывалась как "монета".
     */
    @Test
    void dynamicCurrencyDisplaysItsOwnId() {
        DynamicStoredCurrency dynamic = new DynamicStoredCurrency(id("unknown"));
        assertEquals("sdm_test:unknown", dynamic.getDisplayName().getString());
        assertFalse(dynamic.getDisplayName().getContents() instanceof TranslatableContents);
    }

    // ---- SimpleTextCurrency ----

    @Test
    void simpleTextNormalizesInput() {
        SimpleTextCurrency currency = new SimpleTextCurrency(id("t"), "  ", null);
        assertEquals("sdm_test:t", currency.getDisplayNameValue());
        assertEquals("$", currency.getIconText());
        assertNull(currency.getIconTexture());
        assertThrows(NullPointerException.class, () -> new SimpleTextCurrency(null, "a", "b"));
    }

    @Test
    void simpleTextIconPrefersTexture() {
        assertEquals(new CurrencyIcon(IconType.TEXT, "R"), new SimpleTextCurrency(id("t"), "T", " R ").getIcon());
        assertEquals(new CurrencyIcon(IconType.TEXTURE, id("i.png")),
                new SimpleTextCurrency(id("t"), "T", "R", id("i.png")).getIcon());
    }

    @ParameterizedTest
    @CsvSource({
            "shop.currency.gold, true",
            "sdm:coin.name, true",
            "Gold Coins, false",
            "Рубли, false",
            "nodots, false"
    })
    void simpleTextDetectsTranslationKeys(String name, boolean translatable) {
        SimpleTextCurrency currency = new SimpleTextCurrency(id("t"), name, "$");
        assertEquals(translatable, currency.getDisplayName().getContents() instanceof TranslatableContents, name);
    }

    @Test
    void simpleTextFormat() {
        SimpleTextCurrency currency = new SimpleTextCurrency(id("t"), "T", "$");
        assertEquals("0", currency.format(null));
        assertEquals("1.5", currency.format(new BigDecimal("1.500")));
        assertEquals("100", currency.format(new BigDecimal("1E+2")));
    }

    // ---- ExternalItemCurrency ----

    @Test
    void itemCurrencyStringIdDefaultsToSdmNamespace() {
        assertEquals("sdm:diamond_money", new ExternalItemCurrency("diamond_money", new ItemStack(Items.DIAMOND)).getId().toString());
        assertEquals("mod:x", new ExternalItemCurrency("mod:x", new ItemStack(Items.DIAMOND)).getId().toString());
        assertThrows(NullPointerException.class, () -> new ExternalItemCurrency("Bad Id!:x", new ItemStack(Items.DIAMOND)));
        assertThrows(NullPointerException.class, () -> new ExternalItemCurrency(id("x"), null));
    }

    /**
     * Регрессия: конструктор хранил переданный стек без копии — изменение исходного стека
     * (например, его расход в инвентаре) меняло предмет валюты.
     */
    @Test
    void itemCurrencyDefensivelyCopiesStack() {
        ItemStack source = new ItemStack(Items.DIAMOND, 5);
        ExternalItemCurrency currency = new ExternalItemCurrency(id("x"), source);

        source.setCount(0);
        CompoundTag mutated = new CompoundTag();
        mutated.putBoolean("mutated", true);
        TestItems.withData(source, mutated);

        assertEquals(Items.DIAMOND, currency.getItemType().getItem());
        assertFalse(TestItems.hasData(currency.getItemType()));
        assertEquals(1, currency.getItemType().getCount());
        assertEquals(IconType.ITEM, currency.getIcon().type());
    }

    @Test
    void itemCurrencyRejectsInvalidAmountsWithoutTouchingPlayer() {
        ExternalItemCurrency currency = new ExternalItemCurrency(id("x"), new ItemStack(Items.DIAMOND));

        // null-игрок: метод обязан отказать до обращения к инвентарю
        assertFalse(currency.withdraw(null, null, true));
        assertFalse(currency.withdraw(null, BigDecimal.ZERO, true));
        assertFalse(currency.withdraw(null, new BigDecimal("-1"), true));
        assertFalse(currency.withdraw(null, new BigDecimal("1.5"), true), "дробное количество предметов");
        assertFalse(currency.withdraw(null, new BigDecimal(Long.MAX_VALUE).add(BigDecimal.ONE), true));
        assertFalse(currency.withdraw(null, BigDecimal.valueOf((long) Integer.MAX_VALUE + 1), true));

        assertFalse(currency.deposit(null, new BigDecimal("0.5"), true));
        assertFalse(currency.deposit(null, BigDecimal.ZERO, false));
        assertTrue(currency.deposit(null, new BigDecimal("3.000"), true), "3.000 — целое число");
    }

    @Test
    void itemCurrencyFormat() {
        ExternalItemCurrency currency = new ExternalItemCurrency(id("x"), new ItemStack(Items.DIAMOND));
        assertEquals("1000", currency.format(new BigDecimal("1E+3")));
        assertEquals("0", currency.format(null));
    }
}
