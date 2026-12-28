package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.cache.ClientCache;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopUiScale;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.sdmshop2.libs.shop.register.ShopRegister;
import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.interaction.Button;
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
 * Пак по умолчанию {@code uipacks/sdmshop2}: тот же вид и поведение, что у встроенного окна магазина, собранные из
 * блоков {@link ShopUiBlocks} и нод {@link ShopUiNodes}.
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
        assertEquals(20, found, "comments of the component and screen graphs");
    }

    @Test
    void nodesStructsAndBlocksAreRegistered() {
        for (String id : List.of("SdmShop.Offers", "SdmShop.Price", "SdmShop.Promos", "SdmShop.PromoEffects",
                "SdmShop.Limit", "SdmShop.CanPurchase", "SdmShop.FilterOffers", "SdmShop.CardStatus",
                "SdmShop.PurchaseStatus", "SdmShop.CostLines", "SdmShop.PromoLines", "SdmShop.PaymentOptions",
                "SdmShop.OfferCount", "SdmShop.UiScale", "SdmShop.CompactAmount")) {
            assertTrue(NodeRegistry.find(id).isPresent(), id);
        }
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        for (String function : List.of("Purchase", "ToggleFavorite", "OpenEditor", "Close", "SetUiScale", "ShowToast")) {
            assertTrue(contract.function(function).isPresent(), function);
        }
    }

    @Test
    void screenShowsTheShopLikeTheBuiltInWindow() {
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, ShopUiScreen.data())) {
            screen.instance().flush();
            assertEquals(2, all(screen.root(), "card", new ArrayList<>()).size(), "a card for every offer");
            List<String> titles = all(screen.root(), "title", new ArrayList<>()).stream()
                    .map(w -> ((Label) w).text()).toList();
            assertTrue(titles.contains("Diamond Sword"), titles.toString());
            assertTrue(titles.contains("Bread"), titles.toString());
            assertEquals(ShopUiView.offerCount(2, 2), visibleLabel(screen.root(), "{count}"),
                    "the counter under the shop title");
            assertTrue(shown(one(screen, "edit")) || !Boolean.TRUE.equals(ShopUiScreen.data().get("IsAdmin")));
            assertFalse(shown(one(screen, "empty")), "there are offers");
            assertFalse(shown(one(screen, "purchase")));
            assertFalse(shown(one(screen, "scaleWindow")));
        }
    }

    @Test
    void purchaseResultRedrawsTheWindow() {
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, ShopUiScreen.data())) {
            screen.instance().flush();
            screen.send("PurchaseResult", Args.of(
                    "offer", sword.getUUID().toString(), "ok", true, "message", "Bought Diamond Sword"));
            screen.instance().flush();
            assertEquals(2, all(screen.root(), "card", new ArrayList<>()).size());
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
        List<ShopUiStructs.CostLine> lines = ShopUiView.costLines(sword, "", 2);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).badge(), "emeralds are a standard cost");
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
        assertEquals("-20%", ShopUiView.purchase(sword, "", 1).badgeText());

        ShopUiStructs.Limit limit = ShopUiData.limit(bread);
        assertTrue(limit.limited());
        assertEquals(3, limit.available());
        assertEquals(3, ShopUiData.maxQuantity(bread, ""));
        assertFalse(ShopUiData.canPurchase(bread, "", 4));
        assertEquals("3/10", ShopUiView.card(bread, "").limitText());

        assertTrue(ShopUiData.price(apple, "", 1).surcharged());
        assertEquals(2, ShopUiData.costs(apple, "", 1).size());
        assertFalse(ShopUiData.canPurchase(apple, "", 1), "5 gold ingots are not enough");
        assertFalse(ShopUiView.purchase(apple, "", 1).canBuy());

        assertEquals(2, ShopUiData.paymentGroups(elytra).size());
        assertEquals(2, ShopUiView.paymentOptions(elytra, "", 1).size());
        assertTrue(ShopUiData.cooldownMs(elytra) > 0);
        assertFalse(ShopUiData.conditions(elytra).get(0).met());
        assertFalse(ShopUiData.canPurchase(elytra, "", 1));
        assertTrue(ShopUiView.card(elytra, "").onCooldown());
    }

    @Test
    void editorPreviewShowsSamplesAndBuysWithoutServer() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            List<Widget> buttons = all(screen.root(), "buy", new ArrayList<>());
            assertEquals(4, buttons.size(), "a card for every sample offer");
            assertEquals(List.of(true, true, false, false),
                    buttons.stream().map(button -> ((ShopUiBlocks.PrimaryButton) button).primary()).toList(),
                    "the apple is too expensive, the elytra is on cooldown");
            assertEquals(ShopUiLang.translate("shop.ui.offer_element.button.buy"), ((Button) buttons.get(0)).text(),
                    "{Lang} in markup");
            assertEquals(ShopUiLang.translate("shop.ui.tool_panel.search.placeholder"),
                    ((TextInput) one(screen, "search")).placeholder());
            List<Widget> limits = all(screen.root(), "limit", new ArrayList<>());
            assertTrue(shown(limits.get(1)), "bread shows its limit");
            assertEquals("3/10", visibleLabel(limits.get(1), null));
            assertTrue(shown(all(screen.root(), "cooldown", new ArrayList<>()).get(3)), "elytra is on cooldown");
            assertTrue(shown(all(screen.root(), "priceMissing", new ArrayList<>()).get(2)), "the apple price is red");
            assertEquals(4, all(one(screen, "categories"), "category", new ArrayList<>()).size(),
                    "All + 3 sample categories");
            assertFalse(shown(one(screen, "purchase")));

            // Buy on the sword card opens the purchase window.
            ((Button) buttons.get(0)).click();
            screen.instance().flush();
            assertTrue(shown(one(screen, "purchase")));
            assertEquals("Diamond Sword", text(screen, "purchaseTitle"));
            assertEquals(1, one(screen, "costList").children().size(), "one cost line");
            assertFalse(one(screen, "promoList").children().isEmpty(), "the sword promotion");
            ShopUiBlocks.PrimaryButton confirm = (ShopUiBlocks.PrimaryButton) one(screen, "confirm");
            assertTrue(confirm.enabled());
            assertEquals(ShopUiLang.translate("shop.ui.purchase.button.buy_quantity", "1"), confirm.text());

            ((Button) one(screen, "plus")).click();
            screen.instance().flush();
            assertEquals(1, quantity(screen), "40 emeralds pay for one sword only");

            confirm.click();
            screen.instance().flush();
            assertFalse(shown(one(screen, "purchase")), "the window closes after buying");

            // Bread: the limit leaves 3, Max stops there.
            ((Button) all(screen.root(), "buy", new ArrayList<>()).get(1)).click();
            screen.instance().flush();
            assertEquals("Bread", text(screen, "purchaseTitle"));
            assertEquals(ShopUiLang.translate("shop.ui.purchase.limit_value", "3", "10"), text(screen, "limitText"));
            ((Button) one(screen, "plus")).click();
            screen.instance().flush();
            assertEquals(2, quantity(screen));
            ((Button) one(screen, "max")).click();
            screen.instance().flush();
            assertEquals(3, quantity(screen));
            ((Button) one(screen, "minus")).click();
            screen.instance().flush();
            assertEquals(2, quantity(screen));
            ((Button) one(screen, "closePurchase")).click();
            screen.instance().flush();
            assertFalse(shown(one(screen, "purchase")));

            // Elytra has two payment groups: both are offered in the purchase window.
            ((Button) all(screen.root(), "buy", new ArrayList<>()).get(3)).click();
            screen.instance().flush();
            assertEquals(2, one(screen, "methodList").children().size());
            assertFalse(((Button) one(screen, "confirm")).enabled(), "on cooldown");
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
            assertEquals(4, all(screen.root(), "card", new ArrayList<>()).size(), "Filter Offers keeps the samples");
        }
    }

    @Test
    void categoriesFilterTheOffers() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            // All, Tools, Food, Misc: All is chosen, so Food is the third plain row.
            List<Widget> plain = all(one(screen, "categories"), "plain", new ArrayList<>());
            assertFalse(shown(plain.get(0)), "All is drawn as the chosen row");
            ((Button) plain.get(2)).click();
            screen.instance().flush();
            plain = all(one(screen, "categories"), "plain", new ArrayList<>());
            assertFalse(shown(plain.get(2)), "Food is chosen now");
            assertTrue(shown(plain.get(0)));
            assertEquals(2, all(screen.root(), "card", new ArrayList<>()).size(), "bread and golden apple");
            assertEquals(ShopUiView.offerCount(2, 4), visibleLabel(screen.root(), "{count}"));
        }
    }

    @Test
    void searchAndFilterPillsFilterTheOffers() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            ((TextInput) one(screen, "search")).text("bread");
            screen.instance().flush();
            assertEquals(1, all(screen.root(), "card", new ArrayList<>()).size(), "search by title");
            ((TextInput) one(screen, "search")).text("zzz");
            screen.instance().flush();
            assertTrue(shown(one(screen, "empty")), "nothing found");
            ((TextInput) one(screen, "search")).text("");
            screen.instance().flush();

            assertFalse(shown(one(screen, "discountsOn")));
            ((Button) one(screen, "discountsOff")).click();
            screen.instance().flush();
            assertTrue(shown(one(screen, "discountsOn")), "the pill shows its on look");
            assertEquals(1, all(screen.root(), "card", new ArrayList<>()).size(), "only the sword is on sale");
        }
    }

    @Test
    void scaleWindowChangesTheShopScale() {
        UiContract contract = UiMods.contract(ShopUiScreen.SCREEN).orElseThrow();
        float before = ShopUiScale.get();
        try (UiScreenHandle screen = UiMods.load(ShopUiScreen.SCREEN, Args.of(contract.samples()))) {
            screen.instance().flush();
            ((Button) one(screen, "scale")).click();
            screen.instance().flush();
            assertTrue(shown(one(screen, "scaleWindow")));
            ((Button) one(screen, "scalePlus")).click();
            screen.instance().flush();
            assertEquals(Math.min(ShopUiScale.MAX, before + ShopUiScale.STEP), ShopUiScale.get(), 1e-4);
            assertEquals(ShopUiScale.percent(ShopUiScale.get()), text(screen, "scalePercent"));
            ((Button) one(screen, "scaleDone")).click();
            screen.instance().flush();
            assertFalse(shown(one(screen, "scaleWindow")));
        } finally {
            ShopUiScale.set(before);
        }
    }

    private static int quantity(UiScreenHandle screen) {
        return ((ShopUiBlocks.Quantity) one(screen, "quantity")).quantity();
    }

    private static boolean shown(Widget widget) {
        return widget.visibility() != Visibility.COLLAPSED;
    }

    /**
     * Текст первой видимой надписи под виджетом; {@code id = "{count}"} ищет счётчик предложений в шапке.
     */
    private static String visibleLabel(Widget root, String id) {
        if ("{count}".equals(id)) {
            Widget title = all(root, "title", new ArrayList<>()).get(0);
            for (Widget sibling : title.parent().children()) {
                if (sibling != title && shown(sibling)) return visibleLabel(sibling, null);
            }
            return null;
        }
        if (!shown(root)) return null;
        if (root instanceof Label label) return label.text();
        for (Widget child : root.children()) {
            String text = visibleLabel(child, null);
            if (text != null) return text;
        }
        return null;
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
