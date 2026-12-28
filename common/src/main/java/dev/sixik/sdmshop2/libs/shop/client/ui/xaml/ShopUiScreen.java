package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.cache.PersistentEditSession;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorScreen;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorState;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopExistingSessionModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopUiScale;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopToasts;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.impl.core.DefaultUIContext;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.sdmshop2.utils.ShopUtils;
import dev.sixik.unigui.xaml.component.Args;
import dev.sixik.unigui.xaml.component.ComponentInstance;
import dev.sixik.unigui.xaml.component.Contract;
import dev.sixik.unigui.xaml.component.UiContract;
import dev.sixik.unigui.xaml.pack.UiMods;
import dev.sixik.unigui.xaml.pack.UiPacks;
import dev.sixik.unigui.xaml.pack.UiScreenHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

import static dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.*;

/**
 * Экран магазина из UI-пака: контракт {@value #SCREEN}, открытие и обновление данных.
 *
 * <p>Контракт отдаёт пакам данные (параметры) и действия (функции). Остальное — какие поля показывать, как рисовать
 * скидки и акции — делает граф пака с помощью нод {@link ShopUiNodes}. Пак по умолчанию лежит в
 * {@code uipacks/sdmshop2/}; игрок переделывает его в UI Editor, а покупку всегда проверяет сервер.</p>
 *
 * <p>Магазин открывается этим экраном; встроенный Java-экран остаётся запасным — он открывается, если экран
 * {@value #SCREEN} не нашёлся или не загрузился.</p>
 */
public final class ShopUiScreen {
    /**
     * Идентификатор экрана: пространство имён пака и файл {@code screens/shop.xaml}.
     */
    public static final String SCREEN = "sdmshop2:shop";

    /**
     * Собирает контракт экрана магазина. Sample-данные превью строятся из компонентов магазина, поэтому контракт
     * собирается при {@link #init()}, когда компоненты уже зарегистрированы.
     *
     * @return контракт
     */
    public static UiContract contract() {
        return UiContract.screen(SCREEN)
            .protectFromDeletion()
            .group("SDM Shop")
            .description("SDM Shop window. Data comes as params and from the 'SDM Shop' nodes; purchases go "
                    + "through the Purchase function and are always checked by the server.")
            .param("Title", "string", "Shop", "Window caption")
            .param("IsAdmin", "bool", "false", "Whether the player may open the shop editor")
            .param("Offers", list(OFFER), "All offers of the shop; the 'SDM Shop' nodes give details for each")
            .param("Categories", list(ShopUiStructs.CATEGORY), "Categories; the first one is ALL")
            .param("Currencies", list(ShopUiStructs.CURRENCY), "Currencies with the player's balance")
            .event("OffersChanged", Contract.Direction.IN)
            .event("BalanceChanged", Contract.Direction.IN)
            .event("PurchaseResult", Contract.Direction.IN, "offer:string", "ok:bool", "message:string")
            .function("Purchase", f -> f.input("offer", struct(OFFER)).input("group", "string")
                    .input("quantity", "int").output("accepted", "bool")
                    .description("Sends the purchase to the server. 'accepted' is false when the request was "
                            + "not sent; the answer comes later as the PurchaseResult event. Empty group means "
                            + "the first payment group")
                    .body(ShopUiScreen::purchase))
            .function("ToggleFavorite", f -> f.input("offer", struct(OFFER)).output("favorite", "bool")
                    .description("Adds the offer to favorites or removes it; returns the new state")
                    .body(ShopUiScreen::toggleFavorite))
            .function("OpenEditor", f -> f.output("opened", "bool")
                    .description("Opens the shop editor for admins")
                    .body(ShopUiScreen::openEditor))
            .function("Close", f -> f.description("Closes the window").body(ShopUiScreen::closeScreen))
            .function("SetUiScale", f -> f.input("scale", "float").output("applied", "float")
                    .description("Sets the shop window scale (multiplier over Minecraft GUI Scale, 0.5-1.5) and "
                            + "returns the stored value")
                    .body(ShopUiScreen::setUiScale))
            .function("ShowToast", f -> f.input("text", "string").input("ok", "bool")
                    .description("Shows a short message at the bottom of the window, green or red")
                    .body(ShopUiScreen::showToast))
            .sample("Title", "Shop")
            .sample("IsAdmin", true)
            .sample("Offers", ShopUiSamples.offers())
            .sample("Categories", ShopUiSamples.categories())
            .sample("Currencies", ShopUiSamples.currencies())
            .build();
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(ShopUiScreen.class);
    private static AutoCloseable registration;
    private static boolean failed;
    private static @Nullable UiScreenHandle current;

    private ShopUiScreen() {
    }

    /**
     * Регистрирует структуры, ноды, виджеты и контракт; повторный вызов ничего не делает. Вызывается при запуске
     * клиента, чтобы UI Editor видел экран магазина сразу.
     */
    public static synchronized void init() {
        if (registration != null || failed) return;
        try {
            ShopUiStructs.register();
            ShopUiNodes.register();
            ShopUiWidgets.register();
            ShopUiBlocks.register();
            ShopUiLang.register();
            registration = UiMods.register(contract());
        } catch (RuntimeException | LinkageError broken) {
            // Магазин остаётся рабочим со встроенным экраном.
            failed = true;
            LOGGER.error("Failed to register the {} UI contract; the built-in shop screen is used", SCREEN, broken);
        }
    }

    /**
     * @return есть ли экран {@value #SCREEN} среди загруженных паков
     */
    public static boolean available() {
        init();
        return registration != null && UiPacks.hasScreen(SCREEN);
    }

    /**
     * Открывает экран пака, если он найден.
     *
     * @return {@code true}, если экран открыт; иначе вызывающий открывает Java-экран
     */
    public static boolean tryOpen() {
        if (!available()) return false;
        try {
            close();
            ShopUiPrices.clear();
            UiScreenHandle handle = UiMods.screen(SCREEN, data());
            // Масштаб как у встроенного окна: GUI Scale Minecraft × множитель игрока.
            if (handle.screen() != null) {
                handle.screen().scaleWithGameGui(true);
                if (handle.screen().context() instanceof DefaultUIContext context) {
                    context.scaleProvider(ShopUiScale.provider());
                }
            }
            handle.openGui();
            current = handle;
            requestPrices();
            return true;
        } catch (RuntimeException broken) {
            LOGGER.error("Failed to open UI pack screen {}; using the built-in shop", SCREEN, broken);
            current = null;
            return false;
        }
    }

    /**
     * @return параметры экрана из текущего магазина
     */
    public static Args data() {
        return Args.of(
                "Title", title(),
                "IsAdmin", ShopUtils.isPlayerAdmin(ShopUiData.player()),
                "Offers", ShopUiData.offers(),
                "Categories", ShopUiData.categories(),
                "Currencies", ShopUiData.currencies());
    }

    private static String title() {
        return I18n.get("shop.ui.header.title");
    }

    /**
     * Закрывает экран пака, если он открыт.
     */
    public static void close() {
        UiScreenHandle handle = current;
        current = null;
        if (handle != null && !disposed(handle)) handle.close();
    }

    /**
     * @return открыт ли экран пака
     */
    public static boolean isOpen() {
        UiScreenHandle handle = current;
        return handle != null && !disposed(handle);
    }

    private static boolean disposed(UiScreenHandle handle) {
        ComponentInstance instance = handle.instance();
        return instance == null || instance.disposed();
    }

    // ---------------------------------------------------------------------------------------------
    // Обновления от сети
    // ---------------------------------------------------------------------------------------------

    /**
     * Магазин или товары изменились: обновляет параметры и шлёт {@code OffersChanged}.
     */
    public static void refreshOffers() {
        if (!isOpen()) return;
        UiScreenHandle handle = current;
        handle.set("Offers", ShopUiData.offers());
        handle.set("Categories", ShopUiData.categories());
        handle.send("OffersChanged", Args.empty());
        requestPrices();
    }

    /**
     * Баланс изменился: обновляет валюты и шлёт {@code BalanceChanged}.
     */
    public static void refreshBalance() {
        if (!isOpen()) return;
        UiScreenHandle handle = current;
        handle.set("Currencies", ShopUiData.currencies());
        handle.send("BalanceChanged", Args.empty());
    }

    /**
     * Обновляет всё.
     */
    public static void refreshAll() {
        if (!isOpen()) return;
        current.set("Title", title());
        refreshOffers();
        refreshBalance();
    }

    private static void requestPrices() {
        ShopUiPrices.request(ShopUiData.liveOffers(), () -> {
            if (isOpen()) current.send("OffersChanged", Args.empty());
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Функции контракта
    // ---------------------------------------------------------------------------------------------

    private static Object purchase(ComponentInstance screen, Args args) {
        ShopOffer offer = ShopUiData.offer(args.get("offer"));
        if (offer == null) return false;
        String group = ShopUiData.resolveGroup(offer, args.get("group") instanceof String text ? text : "");
        int quantity = ShopUiData.clampQuantity(args.get("quantity") instanceof Number number ? number.intValue() : 1);
        String offerId = offer.getUUID().toString();
        String title = ShopOfferPresentation.resolveTitle(offer);
        if (ShopUiSamples.isSample(offer)) {
            // Превью в редакторе: сервера нет, отвечаем сразу, чтобы граф пака можно было проверить кнопкой Play.
            boolean ok = ShopUiData.canPurchase(offer, group, quantity);
            screen.send("PurchaseResult", Args.of("offer", offerId, "ok", ok,
                    "message", I18n.get(ok ? "shop.ui.custom_ui.preview_success" : "shop.ui.custom_ui.preview_failed",
                            quantity, title)));
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        ShopNetworkManager.purchaseOffer(offer, group, quantity).whenComplete((ok, error) -> mc.execute(() -> {
            if (screen.disposed()) return;
            boolean success = error == null && Boolean.TRUE.equals(ok);
            String message = success
                    ? I18n.get("shop.ui.purchase.toast.success", quantity, title)
                    : I18n.get("shop.ui.purchase.toast.failed");
            screen.send("PurchaseResult", Args.of("offer", offerId, "ok", success, "message", message));
        }));
        return true;
    }

    private static Object toggleFavorite(ComponentInstance screen, Args args) {
        ShopOffer offer = ShopUiData.offer(args.get("offer"));
        if (offer == null) return false;
        ShopClientCache.toggleFavorite(offer.getUUID());
        boolean favorite = ShopClientCache.isFavorite(offer.getUUID());
        screen.set("Offers", ShopUiData.offers());
        screen.send("OffersChanged", Args.empty());
        return favorite;
    }

    private static Object openEditor(ComponentInstance screen, Args args) {
        if (!ShopUtils.isPlayerAdmin(ShopUiData.player())) return false;
        PersistentEditSession saved = ShopClientCache.getEditSession();
        if (saved != null && saved.shopId() != null && SDMShopClient.Shop != null
                && !saved.shopId().equals(SDMShopClient.Shop.getId())) {
            // Несохранённая сессия другого магазина: спрашиваем игрока, как во встроенном окне.
            OverlayLayer layer = overlay(screen);
            if (layer == null) return false;
            layer.addOverlay(new ShopExistingSessionModal(saved, SDMShopClient.Shop.getId()));
            return false;
        }
        close();
        ShopEditorState.get().startEditor(false);
        ShopEditorScreen.open();
        return true;
    }

    private static Object closeScreen(ComponentInstance screen, Args args) {
        close();
        return null;
    }

    private static Object setUiScale(ComponentInstance screen, Args args) {
        if (args.get("scale") instanceof Number number) ShopUiScale.set(number.floatValue());
        return (double) ShopUiScale.get();
    }

    private static Object showToast(ComponentInstance screen, Args args) {
        String text = args.get("text") instanceof String value ? value : "";
        ShopToasts.show(overlay(screen), text, Boolean.TRUE.equals(args.get("ok")));
        return null;
    }

    /**
     * @return слой подсказок и окон экрана: корень пака или первый {@code OverlayLayer} под ним
     */
    static @Nullable OverlayLayer overlay(ComponentInstance screen) {
        return screen == null ? null : findOverlay(screen.widget());
    }

    private static @Nullable OverlayLayer findOverlay(@Nullable Widget widget) {
        if (widget == null) return null;
        if (widget instanceof OverlayLayer layer) return layer;
        for (Widget child : widget.children()) {
            OverlayLayer found = findOverlay(child);
            if (found != null) return found;
        }
        return null;
    }
}
