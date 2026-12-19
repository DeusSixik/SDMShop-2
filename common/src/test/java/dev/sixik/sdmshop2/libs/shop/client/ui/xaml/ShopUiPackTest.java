package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.cache.ClientCache;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.sdmshop2.libs.shop.register.ShopRegister;
import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.Checkbox;
import dev.sixik.unigui.widgets.interaction.TextInput;
import dev.sixik.unigui.xaml.component.Args;
import dev.sixik.unigui.xaml.component.UiContract;
import dev.sixik.unigui.xaml.logic.node.NodeRegistry;
import dev.sixik.unigui.xaml.pack.AssetPack;
import dev.sixik.unigui.xaml.pack.PackInstallation;
import dev.sixik.unigui.xaml.pack.UiMods;
import dev.sixik.unigui.xaml.pack.UiScreenHandle;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Пак по умолчанию {@code uipacks/sdmshop2}: экран грузится с контрактом магазина, а граф строит каталог нодами
 * {@code SdmShop.*}.
 */
class ShopUiPackTest {
    private PackInstallation installation;
    private ShopOffer sword;

    @BeforeAll
    static void initAll() {
        ShopRegister.init();
        ShopClientCache.setCache(ClientCache.load(Path.of("build/tmp/test_client_cache_ui_pack.json")));
        ShopUiScreen.init();
    }

    @AfterAll
    static void tearDownAll() {
        ShopClientCache.setCache(null);
        SDMShopClient.Shop = null;
    }

    @BeforeEach
    void setUp() throws Exception {
        ShopInstance shop = ShopInstance.createManager(Ids.of("sdm", "ui_pack_test"), true);
        sword = ShopOffer.create(UUID.randomUUID(), false);
        sword.addComponent(new NameComponent("Diamond Sword"));
        sword.addComponent(new ItemRewardComponent(Items.DIAMOND_SWORD, 1));
        sword.addComponent(new ItemCostComponent(Items.EMERALD, 32));
        shop.getEntries().addEntry(sword);
        ShopOffer bread = ShopOffer.create(UUID.randomUUID(), false);
        bread.addComponent(new NameComponent("Bread"));
        bread.addComponent(new ItemRewardComponent(Items.BREAD, 4));
        shop.getEntries().addEntry(bread);
        SDMShopClient.Shop = shop;

        AssetPack pack = AssetPack.openFolder(Path.of(ShopUiPackTest.class.getResource("/uipacks/sdmshop2").toURI()));
        installation = pack.install();
        assertEquals(List.of(), installation.problems());
    }

    @AfterEach
    void tearDown() {
        installation.close();
    }

    @Test
    void graphCommentsAreTranslationKeysWithEnglishAndRussianText() throws Exception {
        Path root = Path.of(ShopUiPackTest.class.getResource("/uipacks/sdmshop2").toURI());
        Path lang = Path.of(ShopUiPackTest.class.getResource("/assets/sdmshop2/lang").toURI());
        String en = Files.readString(lang.resolve("en_us.json"), StandardCharsets.UTF_8);
        String ru = Files.readString(lang.resolve("ru_ru.json"), StandardCharsets.UTF_8);
        Pattern comment = Pattern.compile("<Comment [^>]*Text=\"([^\"]*)\"");
        int found = 0;
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".xaml")).toList()) {
                Matcher matcher = comment.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String key = matcher.group(1);
                    assertTrue(key.startsWith("shop.ui.pack.comment."), file.getFileName() + ": " + key);
                    assertTrue(en.contains("\"" + key + "\""), "en_us has " + key);
                    assertTrue(ru.contains("\"" + key + "\""), "ru_ru has " + key);
                    found++;
                }
            }
        }
        assertEquals(13, found, "comments of the card and the screen graphs");
    }

    @Test
    void nodesAndStructsAreRegistered() {
        for (String id : List.of("SdmShop.Offers", "SdmShop.Price", "SdmShop.Promos", "SdmShop.PromoEffects",
                "SdmShop.Limit", "SdmShop.CanPurchase", "SdmShop.FilterOffers")) {
            assertTrue(NodeRegistry.find(id).isPresent(), id);
        }
        assertTrue(UiMods.contract(ShopUiScreen.SCREEN).isPresent());
    }

    @Test
    void defaultScreenBuildsTheCatalogFromShopNodes() {
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, ShopUiScreen.data())) {
            screen.instance().flush();
            List<Widget> titles = all(screen.root(), "title", new ArrayList<>());
            // Заголовок окна и по строке на товар.
            assertTrue(titles.stream().anyMatch(w -> "Diamond Sword".equals(((Label) w).text())));
            assertTrue(titles.stream().anyMatch(w -> "Bread".equals(((Label) w).text())));

            List<Widget> prices = all(screen.root(), "price", new ArrayList<>());
            assertEquals(2, prices.size(), "a row for every offer");
            String swordPrice = ((Label) prices.get(0)).text();
            assertTrue(swordPrice.startsWith("32 "), swordPrice);

            Button buy = (Button) all(screen.root(), "buy", new ArrayList<>()).get(0);
            assertFalse(buy.enabled(), "no player, no emeralds: the sword cannot be bought");
        }
    }

    @Test
    void purchaseResultIsShownAsMessage() {
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, ShopUiScreen.data())) {
            screen.instance().flush();
            screen.send("PurchaseResult", Args.of(
                    "offer", sword.getUUID().toString(), "ok", true, "message", "Bought Diamond Sword"));
            screen.instance().flush();
            assertEquals("Bought Diamond Sword", ((Label) all(screen.root(), "message", new ArrayList<>()).get(0)).text());
        }
    }

    @Test
    void dataNodesDescribeTheOffer() {
        assertEquals(1, ShopUiData.rewards(sword).size());
        ShopUiStructs.Price price = ShopUiData.price(sword, "", 2);
        assertEquals(64.0, price.total(), 1e-9);
        assertFalse(price.discounted());
        assertEquals(1, ShopUiData.paymentGroups(sword).size());
        assertFalse(ShopUiData.limit(sword).limited());
        assertEquals(2, ShopUiData.filter(null, "ALL", "", true, false, false).size());
        assertEquals(1, ShopUiData.filter(null, "ALL", "bread", true, false, false).size());
    }

    @Test
    void previewSamplesCoverPromosLimitsAndCooldowns() {
        ShopOffer sword = ShopUiSamples.offer(ShopUiSamples.SWORD);
        ShopOffer bread = ShopUiSamples.offer(ShopUiSamples.BREAD);
        ShopOffer apple = ShopUiSamples.offer(ShopUiSamples.APPLE);
        ShopOffer elytra = ShopUiSamples.offer(ShopUiSamples.ELYTRA);
        assertSame(sword, ShopUiData.offer(ShopUiSamples.SWORD.toString()), "samples resolve by id");

        ShopUiStructs.Price swordPrice = ShopUiData.price(sword, "", 1);
        assertTrue(swordPrice.discounted());
        assertEquals(25.6, swordPrice.total(), 1e-9);
        assertEquals(20.0, swordPrice.changePercent(), 1e-9);
        assertTrue(ShopUiData.promos(sword).get(0).active());
        assertTrue(ShopUiData.promos(sword).get(0).remainingMs() > 0);
        assertTrue(ShopUiData.promoEffects(sword, "").get(0).lowersPrice());
        assertTrue(ShopUiData.canPurchase(sword, "", 1));
        assertTrue(ShopUiData.offerData(sword).favorite());

        ShopUiStructs.Limit limit = ShopUiData.limit(bread);
        assertTrue(limit.limited());
        assertEquals(3, limit.available());
        assertEquals(3, ShopUiData.maxQuantity(bread, ""));
        assertFalse(ShopUiData.canPurchase(bread, "", 4));

        assertTrue(ShopUiData.price(apple, "", 1).surcharged());
        assertEquals(2, ShopUiData.costs(apple, "", 1).size());
        assertFalse(ShopUiData.canPurchase(apple, "", 1), "5 gold ingots are not enough");

        assertEquals(2, ShopUiData.paymentGroups(elytra).size());
        assertTrue(ShopUiData.cooldownMs(elytra) > 0);
        assertFalse(ShopUiData.conditions(elytra).get(0).met());
        assertFalse(ShopUiData.canPurchase(elytra, "", 1));
    }

    @Test
    void editorPreviewShowsSamplesAndBuysWithoutServer() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            List<Widget> buttons = all(screen.root(), "buy", new ArrayList<>());
            assertEquals(4, buttons.size(), "a card for every sample offer");
            assertEquals(List.of(true, true, false, false),
                    buttons.stream().map(button -> ((Button) button).enabled()).toList());
            assertTrue(text(screen, "price").startsWith("25.6"), text(screen, "price"));
            assertTrue(one(screen, "sale").visible(), "the sword is on sale");
            assertEquals("-20%", text(screen, "sale"));
            assertTrue(all(screen.root(), "limit", new ArrayList<>()).get(1).visible(), "bread shows its limit");
            assertEquals(ShopUiLang.translate("shop.ui.pack.limit", "3", "10"),
                    ((Label) all(screen.root(), "limit", new ArrayList<>()).get(1)).text());
            assertEquals(ShopUiLang.translate("shop.ui.pack.buy"), ((Button) buttons.get(0)).text(), "{Lang} in markup");
            assertEquals(ShopUiLang.translate("shop.ui.pack.search"), ((TextInput) one(screen, "search")).placeholder());
            assertTrue(all(screen.root(), "cooldown", new ArrayList<>()).get(3).visible(), "elytra is on cooldown");
            assertEquals(4, all(screen.root(), "category", new ArrayList<>()).size(), "All + 3 sample categories");
            assertFalse(one(screen, "purchase").visible());

            // Buy on the sword card opens the purchase window.
            ((Button) buttons.get(0)).click();
            screen.instance().flush();
            assertTrue(one(screen, "purchase").visible());
            assertEquals("Diamond Sword", text(screen, "purchaseTitle"));
            assertEquals(1, all(one(screen, "rewards"), "reward", new ArrayList<>()).size());
            assertEquals(1, all(one(screen, "groups"), "group", new ArrayList<>()).size());
            assertEquals("25.60", text(screen, "amount"));
            assertTrue(one(screen, "base").visible(), "the old price is shown while the sale lasts");
            assertEquals(2, all(one(screen, "promos"), "promo", new ArrayList<>()).size(), "the promo and its effect");
            assertTrue(((Button) one(screen, "confirm")).enabled());

            ((Button) one(screen, "plus")).click();
            screen.instance().flush();
            assertEquals("1", text(screen, "quantity"), "40 emeralds pay for one sword only");

            ((Button) one(screen, "confirm")).click();
            screen.instance().flush();
            assertFalse(one(screen, "purchase").visible(), "the window closes after confirming");
            assertFalse(text(screen, "message").isBlank(), "preview purchase answers without a server");

            // Bread: the limit leaves 3, Max stops there.
            ((Button) all(screen.root(), "buy", new ArrayList<>()).get(1)).click();
            screen.instance().flush();
            assertEquals("Bread", text(screen, "purchaseTitle"));
            assertEquals(ShopUiLang.translate("shop.ui.pack.limit", "3", "10"), text(screen, "limitText"));
            ((Button) one(screen, "plus")).click();
            screen.instance().flush();
            assertEquals("2", text(screen, "quantity"));
            assertEquals("6", text(screen, "amount"));
            ((Button) one(screen, "max")).click();
            screen.instance().flush();
            assertEquals("3", text(screen, "quantity"));
            ((Button) one(screen, "cancel")).click();
            screen.instance().flush();
            assertFalse(one(screen, "purchase").visible());
        }
    }

    @Test
    void previewWorksWithAShopThatHasNoContainers() {
        // В редакторе клиентский магазин бывает пустым экземпляром: getEntries() у него бросает исключение.
        SDMShopClient.Shop = ShopInstance.createManager(Ids.of("sdm", "empty_editor_shop"), false);
        assertTrue(ShopUiData.liveOffers().isEmpty());
        assertEquals(1, ShopUiData.categories().size(), "only ALL");
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            assertEquals(4, all(screen.root(), "buy", new ArrayList<>()).size(), "Filter Offers keeps the samples");
        }
    }

    @Test
    void categoryButtonsFilterTheOffers() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            List<Widget> picks = all(one(screen, "categories"), "pick", new ArrayList<>());
            Button food = (Button) picks.stream().filter(b -> "Food".equals(((Button) b).text())).findFirst().orElseThrow();
            food.click();
            screen.instance().flush();
            assertEquals(2, all(screen.root(), "buy", new ArrayList<>()).size(), "bread and golden apple");
        }
    }

    @Test
    void searchAndSaleToggleFilterTheOffers() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            ((TextInput) one(screen, "search")).text("bread");
            screen.instance().flush();
            assertEquals(1, all(screen.root(), "buy", new ArrayList<>()).size(), "search by title");
            ((TextInput) one(screen, "search")).text("");
            ((Checkbox) one(screen, "discountsOnly")).checked(true);
            screen.instance().flush();
            assertEquals(1, all(screen.root(), "buy", new ArrayList<>()).size(), "only the sword is on sale");
        }
    }

    private static Widget one(UiScreenHandle screen, String id) {
        List<Widget> found = all(screen.root(), id, new ArrayList<>());
        assertFalse(found.isEmpty(), "no widget #" + id);
        return found.get(0);
    }

    private static String text(UiScreenHandle screen, String id) {
        return ((Label) one(screen, id)).text();
    }

    private static List<Widget> all(Widget widget, String id, List<Widget> into) {
        if (id.equals(widget.id())) into.add(widget);
        for (Widget child : widget.children()) all(child, id, into);
        return into;
    }
}
