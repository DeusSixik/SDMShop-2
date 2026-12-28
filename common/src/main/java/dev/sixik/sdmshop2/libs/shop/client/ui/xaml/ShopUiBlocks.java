package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogItem;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostEntry;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopPurchasePolicy;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopRenderElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCatalogElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.*;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.unigui.api.animation.AnimationEasing;
import dev.sixik.unigui.api.animation.TransitionSpec;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.core.InvalidationFlags;
import dev.sixik.unigui.api.event.*;
import dev.sixik.unigui.api.input.MouseCursor;
import dev.sixik.unigui.api.input.PointerButton;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.math.MutableColor;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.impl.widget.WidgetBase;
import dev.sixik.unigui.widgets.containers.*;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.ContextMenu;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.feedback.Tooltip;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.NumberField;
import dev.sixik.unigui.widgets.interaction.SearchField;
import dev.sixik.unigui.xaml.bind.XamlCommand;
import dev.sixik.unigui.xaml.schema.*;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Готовые блоки оформления SDM Shop для XAML: то, что нельзя собрать из стандартных виджетов, — тени и свечение,
 * кнопки с содержимым, отрисовка компонентов товара с их подсказками, переключатель способа оплаты.
 *
 * <p>Пак по умолчанию собирает из них окно магазина; свой пак может использовать их или обычные виджеты.
 * Подсказки и меню открываются в ближайшем {@code OverlayLayer} над виджетом, поэтому корнем экрана должен быть
 * {@code <OverlayLayer>}.</p>
 */
public final class ShopUiBlocks {
    static final String CATEGORY = "SDM Shop";
    private static boolean registered;

    private ShopUiBlocks() {
    }

    /**
     * Регистрирует блоки в схеме UniGUI; повторный вызов ничего не делает.
     */
    public static synchronized void register() {
        if (registered) return;
        SchemaContributions.register(schema -> {
            schema.define("SdmShopPanel", () -> panel(Panel.class, Panel::new, "Surface with shadow, highlight, "
                    + "hover glow and click; children are laid out like VBox/HBox (orientation)").build());
            schema.define("SdmShopButton", ShopUiBlocks::button);
            schema.define("SdmShopPrimaryButton", ShopUiBlocks::primaryButton);
            schema.define("SdmShopSearch", ShopUiBlocks::search);
            schema.define("SdmShopQuantity", ShopUiBlocks::quantity);
            schema.define("SdmShopOfferRewards", ShopUiBlocks::rewards);
            schema.define("SdmShopOfferBadges", ShopUiBlocks::badges);
            schema.define("SdmShopCosts", ShopUiBlocks::costs);
            schema.define("SdmShopPaymentSwitch", ShopUiBlocks::paymentSwitch);
        });
        registered = true;
    }

    // ---------------------------------------------------------------------------------------------
    // Схема
    // ---------------------------------------------------------------------------------------------

    private static Meta meta(String description) {
        return Meta.category(CATEGORY).description(description);
    }

    private static Meta action(String payload, String when) {
        return Meta.category("Behavior").kind(ValueKind.BINDING_OR_ACTION).payload(payload)
                .description("Named command invoked when " + when + ".");
    }

    private static XamlCommand command(String property, String name, LoadContext context) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException(property + " needs a command name");
        return context.commands().command(normalized)
                .orElseThrow(() -> new IllegalArgumentException("Unknown command '" + normalized + "'"));
    }

    private static <T extends Panel> TypeInfo.Builder<T> panel(Class<T> type, Supplier<T> factory, String description) {
        return shown(TypeInfo.of(Schema.name(type == Panel.class ? "SdmShopPanel" : type.getSimpleName()), type,
                        factory))
                .describe(type.getSimpleName(), CATEGORY, description)
                .content((parent, child) -> {
                    parent.addChild(child);
                    parent.applyQueuedMutations();
                })
                .property("shadowColor", Converters.COLOR, (w, c) -> w.shadowColor = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.shadowColor), meta("Drop shadow color (alpha = density)."))
                .property("shadowSize", Converters.FLOAT, (w, v) -> w.shadowSize = v, w -> w.shadowSize,
                        meta("Shadow spread."))
                .property("shadowOffset", Converters.FLOAT, (w, v) -> w.shadowOffset = v, w -> w.shadowOffset,
                        meta("Shadow vertical offset."))
                .property("highlightColor", Converters.COLOR, (w, c) -> w.highlightColor = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.highlightColor), meta("Thin light line along the top edge."))
                .property("spotlightColor", Converters.COLOR, (w, c) -> w.spotlightColor = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.spotlightColor), meta("Soft radial glow in the middle."))
                .property("glowColor", Converters.COLOR, (w, c) -> w.glowColor = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.glowColor), meta("Glow around the panel while hovered."))
                .property("hoverBackground", Converters.COLOR, (w, c) -> w.hoverBackground = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.hoverBackground), meta("Background while hovered (0 = none)."))
                .property("hoverBorderColor", Converters.COLOR, (w, c) -> w.hoverBorder = c.toArgbInt(),
                        w -> MutableColor.fromArgb(w.hoverBorder), meta("Border while hovered (0 = none)."))
                .property("enterIndex", Converters.INT, (w, v) -> w.enter(v), w -> w.enterIndex,
                        meta("Fade in on creation; later indexes fade slightly slower. -1 = off."))
                .property("tooltip", Converters.STRING, (w, v) -> w.tooltip(v), w -> w.tooltipText,
                        meta("Hint shown while hovered."))
                .property("ownClicksOnly", Converters.BOOLEAN, (w, v) -> w.ownClicksOnly = v, w -> w.ownClicksOnly,
                        meta("onClick fires only for clicks on the panel itself, not on its children "
                                + "(a backdrop that closes a window)."))
                .propertyWithContext("onClick", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onClick", name, context);
                    w.clickable = true;
                    w.mouseCursor(MouseCursor.POINTER);
                    w.onPanelClick = event -> run.execute(w, event);
                }, action("", "the panel is clicked outside its buttons"));
    }

    /**
     * {@code shown="false"} убирает виджет из раскладки (обычное {@code visible} оставляет пустое место).
     */
    private static <T extends WidgetBase> TypeInfo.Builder<T> shown(TypeInfo.Builder<T> builder) {
        return builder.property("shown", Converters.BOOLEAN,
                (w, v) -> w.visibility(v ? Visibility.VISIBLE : Visibility.COLLAPSED),
                w -> w.visibility() != Visibility.COLLAPSED,
                meta("false hides the widget and frees its place in the layout."));
    }

    private static <T extends Button> TypeInfo.Builder<T> buttonLook(TypeInfo.Builder<T> builder) {
        return builder
                .property("textColor", Converters.COLOR, (w, c) -> w.textColor().set(c),
                        w -> MutableColor.fromArgb(w.textColor().toArgbInt()), meta("Text color."))
                .property("hoverBackground", Converters.COLOR, (w, c) -> w.hoverBackground().set(c),
                        w -> MutableColor.fromArgb(w.hoverBackground().toArgbInt()), meta("Background while hovered."))
                .property("pressedBackground", Converters.COLOR, (w, c) -> w.pressedBackground().set(c),
                        w -> MutableColor.fromArgb(w.pressedBackground().toArgbInt()), meta("Background while pressed."))
                .property("textPaddingX", Converters.FLOAT, Button::textPaddingX, Button::textPaddingX,
                        meta("Horizontal padding around the content."))
                .property("textPaddingY", Converters.FLOAT, Button::textPaddingY, Button::textPaddingY,
                        meta("Vertical padding around the content."));
    }

    private static TypeInfo<?> button() {
        return shown(buttonLook(TypeInfo.of(Schema.name("SdmShopButton"), ContentButton.class, ContentButton::new)))
                .describe("SdmShopButton", CATEGORY, "Button whose content is any widgets (icon, text, badges)")
                .content((parent, child) -> {
                    parent.row.addChild(child);
                    parent.row.applyQueuedMutations();
                })
                .exportsChildren(w -> w.row.children())
                .property("spacing", Converters.FLOAT, (w, v) -> w.row.spacing(v), w -> w.row.spacing(),
                        meta("Gap between content widgets."))
                .property("centered", Converters.BOOLEAN, (w, v) -> w.row.layout(st -> st.justifyContent(
                        v ? Justify.CENTER : Justify.START)), w -> false, meta("Center the content."))
                .property("vertical", Converters.BOOLEAN, (w, v) -> w.row.orientation(v ? Orientation.VERTICAL
                        : Orientation.HORIZONTAL), w -> w.row.orientation() == Orientation.VERTICAL,
                        meta("Stack the content vertically."))
                .property("tooltip", Converters.STRING, (w, v) -> w.tooltip.text(v), w -> w.tooltip.text,
                        meta("Hint shown while hovered."))
                .propertyWithContext("onClick", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onClick", name, context);
                    w.onClick(event -> run.execute(w, event));
                }, action("", "the button is clicked"))
                .build();
    }

    private static TypeInfo<?> primaryButton() {
        return shown(TypeInfo.of(Schema.name("SdmShopPrimaryButton"), PrimaryButton.class, PrimaryButton::new))
                .describe("SdmShopPrimaryButton", CATEGORY, "Golden call-to-action button")
                .property("text", Converters.STRING, Button::text, Button::text, meta("Caption."))
                .property("primary", Converters.BOOLEAN, (w, v) -> w.primary(v), w -> w.primary(),
                        meta("Golden when true, muted when false."))
                .property("danger", Converters.BOOLEAN, PrimaryButton::danger, w -> w.danger,
                        meta("Red 'cannot buy' look; wins over primary."))
                .propertyWithContext("onClick", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onClick", name, context);
                    w.onClick(event -> run.execute(w, event));
                }, action("", "the button is clicked"))
                .build();
    }

    private static TypeInfo<?> search() {
        return TypeInfo.of(Schema.name("SdmShopSearch"), Search.class, Search::new)
                .describe("SdmShopSearch", CATEGORY, "Search box in the shop style")
                .property("text", Converters.STRING, (w, v) -> w.text(v), Search::text, meta("Typed text."))
                .property("placeholder", Converters.STRING, (w, v) -> w.placeholder(v), w -> w.placeholder(),
                        meta("Hint shown while empty."))
                .propertyWithContext("onTextChanged", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onTextChanged", name, context);
                    w.onTextChanged(event -> run.execute(w, event));
                }, action("text:string", "the text changes"))
                .build();
    }

    private static TypeInfo<?> quantity() {
        return TypeInfo.of(Schema.name("SdmShopQuantity"), Quantity.class, Quantity::new)
                .describe("SdmShopQuantity", CATEGORY, "Whole number input in the shop style")
                .property("maximum", Converters.INT, Quantity::maximum, w -> w.maximum,
                        meta("Largest value (smallest is 1)."))
                .property("quantity", Converters.INT, Quantity::quantity, Quantity::quantity,
                        meta("Current value."))
                .propertyWithContext("onQuantityChanged", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onQuantityChanged", name, context);
                    w.onValueChanged(event -> {
                        if (!w.syncing) run.execute(w, event);
                    });
                }, action("quantity:int", "the player types a new value"))
                .build();
    }

    private static TypeInfo<?> rewards() {
        return TypeInfo.of(Schema.name("SdmShopOfferRewards"), Rewards.class, Rewards::new)
                .describe("SdmShopOfferRewards", CATEGORY, "Everything the offer gives, drawn by its components "
                        + "with their tooltips")
                .property("offer", Converters.STRING, Rewards::offer, w -> w.offer, meta("Offer id."))
                .property("viewportHeight", Converters.FLOAT, Rewards::viewportHeight, w -> w.viewportHeight,
                        meta("Fixed height that scrolls large bundles; 0 = as tall as needed."))
                .property("collapseParent", Converters.BOOLEAN, (w, v) -> w.collapseParent = v,
                        w -> w.collapseParent, meta("Hide the parent too when the offer shows nothing."))
                .build();
    }

    private static TypeInfo<?> badges() {
        return TypeInfo.of(Schema.name("SdmShopOfferBadges"), Badges.class, Badges::new)
                .describe("SdmShopOfferBadges", CATEGORY, "Badges of the offer components (discount, bundle, ...)")
                .property("offer", Converters.STRING, Badges::offer, w -> w.offer, meta("Offer id."))
                .property("group", Converters.STRING, Badges::group, w -> w.group, meta("Payment group."))
                .property("promoBadge", Converters.BOOLEAN, Badges::promoBadge, w -> w.promoBadge,
                        meta("Add a -N% / +N% badge for promotions when no component shows one."))
                .build();
    }

    private static TypeInfo<?> costs() {
        return TypeInfo.of(Schema.name("SdmShopCosts"), Costs.class, Costs::new)
                .describe("SdmShopCosts", CATEGORY, "Unit price of a payment group drawn by its cost components; "
                        + "changed prices are struck through")
                .property("offer", Converters.STRING, Costs::offer, w -> w.offer, meta("Offer id."))
                .property("group", Converters.STRING, Costs::group, w -> w.group, meta("Payment group."))
                .property("index", Converters.INT, Costs::index, w -> w.index,
                        meta("Show only this cost of the group; -1 = all, joined with '+'."))
                .property("revision", Converters.INT, Costs::revision, w -> w.revision,
                        meta("Change to redraw (e.g. when server prices arrive)."))
                .build();
    }

    private static TypeInfo<?> paymentSwitch() {
        return TypeInfo.of(Schema.name("SdmShopPaymentSwitch"), PaymentSwitch.class, PaymentSwitch::new)
                .describe("SdmShopPaymentSwitch", CATEGORY, "Switches the payment group of an offer: a toggle for "
                        + "two groups, a menu for more; hover lists all groups")
                .property("offer", Converters.STRING, PaymentSwitch::offer, w -> w.offer, meta("Offer id."))
                .property("group", Converters.STRING, PaymentSwitch::group, PaymentSwitch::group,
                        meta("Chosen payment group."))
                .property("revision", Converters.INT, PaymentSwitch::revision, w -> w.revision,
                        meta("Change to redraw (e.g. when the balance changes)."))
                .propertyWithContext("onGroupChanged", Converters.STRING, (w, name, context) -> {
                    XamlCommand run = command("onGroupChanged", name, context);
                    w.onChanged = event -> run.execute(w, event);
                }, action("group:string", "the player picks another group"))
                .build();
    }

    // ---------------------------------------------------------------------------------------------
    // Общее
    // ---------------------------------------------------------------------------------------------

    static @Nullable OverlayLayer overlayOf(@Nullable Widget widget) {
        for (Widget at = widget; at != null; at = at.parent()) {
            if (at instanceof OverlayLayer layer) return layer;
        }
        return null;
    }

    private static @Nullable ShopOffer offerOf(String id) {
        return id == null || id.isBlank() ? null : ShopUiData.offer(id);
    }

    private static Widget plus() {
        Label plus = new Label("+");
        plus.color().setArgb(ShopTheme.TEXT_MUTED);
        plus.layout(s -> s.alignSelf(Align.CENTER).margin(0.0f, 1.0f));
        return plus;
    }

    /**
     * Виджет стоимости: перечёркнутая старая цена, если акция её изменила, иначе собственный вид компонента.
     */
    static ShopComponentPanel costWidget(CostEntry cost, Map<CostComponent, Double> unitPrices) {
        CostComponent comp = cost.component();
        if (ShopOfferPresentation.isStandardCostComponent(comp)) {
            double base = comp.getBaseAmount();
            double actual = unitPrices.getOrDefault(comp, base);
            if (Math.abs(actual - base) > 1e-6) {
                return new ShopComponentPanel(List.of(() -> ShopRenderWidgets.discountedCost(comp.getRenderIcon(),
                        ShopOfferPresentation.formatAmount(base), ShopOfferPresentation.formatAmount(actual),
                        actual < base, actual <= 1e-6)));
            }
        }
        return new ShopComponentPanel(List.of(cost::createRender));
    }

    /**
     * Подсказка, которую виджет вешает на ближайший слой, когда попадает в дерево экрана.
     */
    static final class LazyTooltip {
        private final Widget anchor;
        private String text = "";
        private @Nullable Tooltip tooltip;
        private @Nullable OverlayLayer layer;

        LazyTooltip(Widget anchor) {
            this.anchor = anchor;
        }

        void text(String value) {
            text = value == null ? "" : value;
            detach();
        }

        void tick() {
            if (tooltip != null || text.isBlank()) return;
            layer = overlayOf(anchor);
            if (layer == null) return;
            tooltip = new Tooltip(anchor, text);
            layer.addOverlay(tooltip);
        }

        void detach() {
            if (tooltip != null) {
                if (layer != null) layer.removeOverlay(tooltip);
                tooltip.dispose();
            }
            tooltip = null;
            layer = null;
        }
    }

    /**
     * Панели компонентов вешают подсказки предметов на слой экрана, когда тот известен.
     */
    abstract static class ComponentHost extends LinearBox {
        final List<ShopComponentPanel> panels = new ArrayList<>();
        private @Nullable OverlayLayer layer;
        private boolean dirty = true;

        ComponentHost(Orientation orientation) {
            super(orientation);
            themeEnabled(false);
            backgroundVisible(false);
            borderVisible(false);
        }

        void dirty() {
            dirty = true;
            invalidate(InvalidationFlags.LAYOUT);
        }

        abstract void rebuild();

        ShopComponentPanel own(ShopComponentPanel panel) {
            panels.add(panel);
            if (layer != null) panel.attachTooltips(layer);
            return panel;
        }

        void clear() {
            for (ShopComponentPanel panel : panels) {
                panel.attachTooltips(null);
                panel.dispose();
            }
            panels.clear();
            clearChildren();
        }

        @Override
        public void tick(FrameContext frame) {
            if (dirty) {
                dirty = false;
                clear();
                rebuild();
            }
            OverlayLayer now = overlayOf(this);
            if (now != layer) {
                layer = now;
                for (ShopComponentPanel panel : panels) panel.attachTooltips(layer);
            }
            super.tick(frame);
        }

        @Override
        public void dispose() {
            clear();
            super.dispose();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Виджеты
    // ---------------------------------------------------------------------------------------------

    /**
     * Поверхность с тенью, светлой кромкой, свечением при наведении и нажатием по свободному месту.
     */
    public static class Panel extends LinearBox {
        int shadowColor;
        float shadowSize = 3.0f;
        float shadowOffset = 1.0f;
        int highlightColor;
        int spotlightColor;
        int glowColor;
        int hoverBackground;
        int hoverBorder;
        int enterIndex = -1;
        String tooltipText = "";
        boolean clickable;
        boolean ownClicksOnly;
        @Nullable EventListener<PointerReleasedEvent> onPanelClick;
        private final LazyTooltip tooltip = new LazyTooltip(this);
        private boolean hovered;
        private boolean pressed;
        private float hoverAmount;
        private int baseBackground;
        private int baseBorder;
        private boolean baseKnown;

        public Panel() {
            super(Orientation.VERTICAL);
            themeEnabled(false);
            on(PointerEnteredEvent.TYPE, event -> hover(true));
            on(PointerExitedEvent.TYPE, event -> {
                pressed = false;
                hover(false);
            });
            on(PointerPressedEvent.TYPE, event -> {
                if (event.phase() != EventPhase.CAPTURE && event.button() == PointerButton.PRIMARY) pressed = true;
            });
            on(PointerReleasedEvent.TYPE, event -> {
                if (event.phase() == EventPhase.CAPTURE || event.button() != PointerButton.PRIMARY) return;
                boolean click = pressed;
                pressed = false;
                if (!click || event.isCancelled() || !clickable || onPanelClick == null) return;
                if (ownClicksOnly ? event.target() != this : insideButton(event.target())) return;
                onPanelClick.handle(event);
            });
        }

        private boolean insideButton(@Nullable Widget target) {
            for (Widget at = target; at != null && at != this; at = at.parent()) {
                if (at instanceof Button) return true;
            }
            return false;
        }

        void tooltip(String text) {
            tooltipText = text == null ? "" : text;
            tooltip.text(tooltipText);
        }

        void enter(int index) {
            enterIndex = index;
            if (index < 0) return;
            opacity(0.0f);
            animateOpacity(1.0f, TransitionSpec.of(ShopTheme.ANIM_FAST + Math.min(index, 12) * 0.018f,
                    AnimationEasing.EASE_OUT));
        }

        private void hover(boolean value) {
            hovered = value;
            if (hoverBackground == 0 && hoverBorder == 0) return;
            if (!baseKnown) {
                baseBackground = background().toArgbInt();
                baseBorder = borderColor().toArgbInt();
                baseKnown = true;
            }
            TransitionSpec spec = TransitionSpec.of(ShopTheme.ANIM_FAST, AnimationEasing.EASE_OUT);
            if (hoverBackground != 0) {
                animateBackgroundColor(ShopTheme.color(value ? hoverBackground : baseBackground), spec);
            }
            if (hoverBorder != 0) animateBorderColor(ShopTheme.color(value ? hoverBorder : baseBorder), spec);
        }

        @Override
        public void tick(FrameContext frame) {
            tooltip.tick();
            float target = hovered && glowColor != 0 ? 1.0f : 0.0f;
            if (hoverAmount != target) {
                float dt = frame == null || frame.deltaSeconds() <= 0.0f ? 1.0f / 60.0f : frame.deltaSeconds();
                float step = dt / ShopTheme.ANIM_NORMAL;
                hoverAmount = target > hoverAmount ? Math.min(target, hoverAmount + step)
                        : Math.max(target, hoverAmount - step);
                invalidate(InvalidationFlags.VISUAL);
            }
            super.tick(frame);
        }

        @Override
        protected void paintSurface(DrawScope draw) {
            RectView b = layoutBounds();
            float r = radius();
            float t = hoverAmount;
            if (shadowColor != 0) {
                ShopEffects.shadow(draw, b.x(), b.y(), b.width(), b.height(), r, shadowColor,
                        shadowSize + 2.0f * t, shadowOffset + t);
            }
            if (t > 0.01f) {
                ShopEffects.shadow(draw, b.x(), b.y(), b.width(), b.height(), r,
                        ShopTheme.withAlpha(glowColor, t), 3.0f, 0.0f);
            }
            super.paintSurface(draw);
            if (spotlightColor != 0 && b.width() > 4.0f && b.height() > 4.0f) {
                ShopEffects.radialGlow(draw, b.x() + b.width() * 0.5f, b.y() + b.height() * 0.5f,
                        Math.min(b.width(), b.height()) * 0.5f, spotlightColor, 9);
            }
            if (highlightColor != 0) ShopEffects.topHighlight(draw, b.x(), b.y(), b.width(), r, highlightColor);
        }

        @Override
        public void dispose() {
            tooltip.detach();
            super.dispose();
        }
    }

    /**
     * Кнопка, внутри которой любые виджеты; нажатие ловит сама кнопка, а не её содержимое.
     */
    public static class ContentButton extends ShopContentButton {
        final LinearBox row;
        final LazyTooltip tooltip = new LazyTooltip(this);

        public ContentButton() {
            this(new LinearBox(Orientation.HORIZONTAL));
        }

        private ContentButton(LinearBox row) {
            super(row);
            this.row = row;
            row.themeEnabled(false);
            row.backgroundVisible(false);
            row.borderVisible(false);
            row.layout(s -> s.alignItems(Align.CENTER).widthPercent(100.0f).minWidth(0.0f));
            ShopStyles.button(this);
            textPadding(5.0f, 2.0f);
        }

        @Override
        public void tick(FrameContext frame) {
            tooltip.tick();
            super.tick(frame);
        }

        @Override
        public void dispose() {
            tooltip.detach();
            super.dispose();
        }
    }

    /**
     * Золотая кнопка действия; {@code danger} — красная «купить нельзя».
     */
    public static class PrimaryButton extends ShopPrimaryButton {
        boolean danger;

        public PrimaryButton() {
            super("");
        }

        @Override
        public ShopPrimaryButton primary(boolean value) {
            super.primary(value);
            if (danger) danger(true);
            return this;
        }

        void danger(boolean value) {
            danger = value;
            if (value) {
                background().setArgb(ShopTheme.BUY_BG_DISABLED);
                hoverBackground().setArgb(ShopTheme.BUY_BG_DISABLED);
                pressedBackground().setArgb(ShopTheme.BUY_BG_DISABLED);
                borderColor().setArgb(ShopTheme.DANGER_SOFT_BORDER);
                textColor().setArgb(ShopTheme.DANGER);
            } else {
                super.primary(primary());
            }
        }
    }

    /**
     * Поле поиска в цветах магазина.
     */
    public static class Search extends SearchField {
        public Search() {
            ShopStyles.textInput(this);
            searchChangeDebounceSeconds(0.05f);
        }
    }

    /**
     * Целое число от 1 до максимума в цветах магазина.
     */
    public static class Quantity extends NumberField {
        boolean syncing;
        int maximum = 9999;

        public Quantity() {
            ShopStyles.textInput(this);
            step(1.0);
            range(1.0, 9999.0);
            value(1.0);
        }

        void maximum(int max) {
            maximum = Math.max(1, max);
            syncing = true;
            try {
                range(1.0, Math.max(1, max));
            } finally {
                syncing = false;
            }
        }

        int quantity() {
            return (int) Math.round(value());
        }

        void quantity(int value) {
            if (quantity() == value) return;
            syncing = true;
            try {
                value(value);
            } finally {
                syncing = false;
            }
        }
    }

    /**
     * Награды товара: виджеты его компонентов с подсказками.
     */
    public static class Rewards extends ComponentHost {
        String offer = "";
        float viewportHeight;
        boolean collapseParent;

        public Rewards() {
            super(Orientation.VERTICAL);
            layout(s -> s.widthPercent(100.0f).minWidth(0.0f));
        }

        void offer(String value) {
            offer = value == null ? "" : value;
            dirty();
        }

        void viewportHeight(float value) {
            viewportHeight = Math.max(0.0f, value);
            dirty();
        }

        @Override
        void rebuild() {
            ShopOffer shopOffer = offerOf(offer);
            List<ShopRenderElement> elements = shopOffer == null ? List.of()
                    : new ShopCatalogItem(shopOffer).getRenderElements();
            // Бейджи показывает SdmShopOfferBadges; здесь они уходят в скрытый контейнер.
            ShopComponentPanel panel = own(new ShopComponentPanel(elements, new VBox(), viewportHeight));
            panel.layout(s -> s.widthPercent(100.0f).minWidth(0.0f));
            addChild(panel);
            boolean empty = panel.getContentCount() == 0;
            visibility(empty ? Visibility.COLLAPSED : Visibility.VISIBLE);
            if (collapseParent && parent() != null) {
                if (parent() instanceof dev.sixik.unigui.impl.widget.WidgetBase host) {
                    host.visibility(empty ? Visibility.COLLAPSED : Visibility.VISIBLE);
                }
            }
        }
    }

    /**
     * Бейджи компонентов товара и, по желанию, бейдж акции -N% / +N%.
     */
    public static class Badges extends ComponentHost {
        String offer = "";
        String group = "";
        boolean promoBadge;

        public Badges() {
            super(Orientation.HORIZONTAL);
            spacing(3.0f);
            layout(s -> s.alignItems(Align.CENTER));
        }

        void offer(String value) {
            offer = value == null ? "" : value;
            dirty();
        }

        void group(String value) {
            group = value == null ? "" : value;
            dirty();
        }

        void promoBadge(boolean value) {
            promoBadge = value;
            dirty();
        }

        @Override
        void rebuild() {
            ShopOffer shopOffer = offerOf(offer);
            boolean any = false;
            if (shopOffer != null) {
                WrapPanel strip = new WrapPanel().spacing(3.0f).lineSpacing(3.0f);
                ShopComponentPanel panel = own(new ShopComponentPanel(
                        new ShopCatalogItem(shopOffer).getRenderElements(), strip));
                if (!strip.children().isEmpty()) {
                    addChild(strip);
                    any = true;
                }
                panel.dispose();
                panels.remove(panel);
                if (!any && promoBadge) {
                    String groupId = ShopUiData.resolveGroup(shopOffer, group);
                    CostGroup costGroup = ShopUiData.costGroup(shopOffer, groupId);
                    if (costGroup != null) {
                        ShopOfferPresentation.GroupPriceSummary summary = ShopOfferPresentation.summarizeGroupPrices(
                                costGroup, ShopUiData.unitPrices(shopOffer, groupId));
                        if (summary.hasDiscount() || summary.hasSurcharge()) {
                            addChild(ShopRenderWidgets.badge((summary.hasDiscount() ? "-" : "+")
                                            + ShopOfferPresentation.formatAmount(summary.changePercent()) + "%",
                                    summary.hasDiscount() ? ShopTheme.DISCOUNT_BADGE : ShopTheme.SURGE_BADGE, 0));
                            any = true;
                        }
                    }
                }
            }
            visibility(any ? Visibility.VISIBLE : Visibility.COLLAPSED);
        }
    }

    /**
     * Цена группы за единицу, нарисованная её компонентами.
     */
    public static class Costs extends ComponentHost {
        String offer = "";
        String group = "";
        int index = -1;
        int revision;

        public Costs() {
            super(Orientation.HORIZONTAL);
            spacing(3.0f);
            layout(s -> s.alignItems(Align.CENTER));
        }

        void offer(String value) {
            offer = value == null ? "" : value;
            dirty();
        }

        void group(String value) {
            group = value == null ? "" : value;
            dirty();
        }

        void index(int value) {
            index = value;
            dirty();
        }

        void revision(int value) {
            revision = value;
            dirty();
        }

        @Override
        void rebuild() {
            ShopOffer shopOffer = offerOf(offer);
            if (shopOffer == null) return;
            String groupId = ShopUiData.resolveGroup(shopOffer, group);
            CostGroup costGroup = ShopUiData.costGroup(shopOffer, groupId);
            if (costGroup == null) return;
            Map<CostComponent, Double> prices = ShopUiData.unitPrices(shopOffer, groupId);
            List<CostEntry> entries = costGroup.costs();
            for (int i = 0; i < entries.size(); i++) {
                if (index >= 0 && i != index) continue;
                if (index < 0 && i > 0) addChild(plus());
                ShopComponentPanel view = own(costWidget(entries.get(i), prices));
                view.layout(s -> s.flexNone());
                addChild(view);
            }
        }
    }

    /**
     * Переключатель группы оплаты: «⇄ 1/2» для двух групп, меню для большего числа; подсказка показывает все группы.
     */
    public static class PaymentSwitch extends Box {
        String offer = "";
        private String group = "";
        int revision;
        @Nullable EventListener<Event> onChanged;
        private @Nullable OverlayLayer layer;
        private @Nullable ShopWidgetTooltip hint;
        private final List<ShopComponentPanel> hintPanels = new ArrayList<>();
        private final List<ShopComponentPanel> menuPanels = new ArrayList<>();
        private @Nullable ContextMenu menu;
        private @Nullable Button trigger;
        private boolean dirty = true;
        private float clickX = -1.0f;
        private float clickY = -1.0f;

        public PaymentSwitch() {
            themeEnabled(false);
            backgroundVisible(false);
            borderVisible(false);
            layout(s -> s.flexNone());
        }

        void offer(String value) {
            offer = value == null ? "" : value;
            dirty = true;
        }

        String group() {
            return group;
        }

        void group(String value) {
            group = value == null ? "" : value;
            dirty = true;
        }

        void revision(int value) {
            revision = value;
            dirty = true;
        }

        private List<CostGroup> groups(ShopOffer shopOffer) {
            return ShopOfferPresentation.resolveCostGroups(shopOffer);
        }

        private int current(List<CostGroup> groups, ShopOffer shopOffer) {
            String id = ShopUiData.resolveGroup(shopOffer, group);
            for (int i = 0; i < groups.size(); i++) if (groups.get(i).groupId().equals(id)) return i;
            return 0;
        }

        private void pick(String id) {
            group = id;
            dirty = true;
            if (onChanged != null) onChanged.handle(new ButtonClickEvent(this));
        }

        @Override
        public void tick(FrameContext frame) {
            OverlayLayer now = overlayOf(this);
            if (dirty || now != layer) {
                dirty = false;
                layer = now;
                rebuild();
            }
            super.tick(frame);
        }

        private void rebuild() {
            closeMenu();
            detachHint();
            clearChildren();
            trigger = null;
            ShopOffer shopOffer = offerOf(offer);
            if (shopOffer == null) return;
            List<CostGroup> groups = groups(shopOffer);
            if (groups.size() <= 1) {
                visibility(Visibility.COLLAPSED);
                return;
            }
            visibility(Visibility.VISIBLE);
            int index = current(groups, shopOffer);
            Button button = new Button("⇄ " + (index + 1) + "/" + groups.size() + (groups.size() > 2 ? " ▾" : ""));
            style(button, groups, index, shopOffer);
            if (groups.size() == 2) {
                button.onClick(e -> pick(groups.get(index == 0 ? 1 : 0).groupId()));
            } else {
                button.on(PointerPressedEvent.TYPE, e -> {
                    clickX = e.rootX();
                    clickY = e.rootY();
                });
                button.onClick(e -> openMenu(groups, index, shopOffer));
            }
            trigger = button;
            addChild(button);
            attachHint(groups, index, shopOffer);
        }

        private void style(Button button, List<CostGroup> groups, int index, ShopOffer shopOffer) {
            Player player = ShopUiData.player();
            boolean currentOk = player == null || affordable(groups.get(index), shopOffer, player);
            boolean another = false;
            if (!currentOk) {
                for (int i = 0; i < groups.size() && !another; i++) {
                    if (i != index && affordable(groups.get(i), shopOffer, player)) another = true;
                }
            }
            ShopStyles.surface(button, ShopTheme.BG_SLOT, another ? ShopTheme.SUCCESS : ShopTheme.BORDER_SLOT,
                    ShopTheme.RADIUS_SLOT);
            button.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
            button.pressedBackground().setArgb(ShopTheme.BG_CARD);
            button.textColor().setArgb(another ? ShopTheme.SUCCESS : ShopTheme.TEXT_GOLD);
            button.focusRingVisible(false);
            button.mouseCursor(MouseCursor.POINTER);
            button.textPadding(4.0f, 1.0f);
            button.layout(s -> s.height(19.0f).flexNone().margin(0.0f, 1.0f));
        }

        private static boolean affordable(CostGroup costGroup, ShopOffer shopOffer, @Nullable Player player) {
            if (ShopUiSamples.isSample(shopOffer)) {
                for (ShopUiStructs.Cost cost : ShopUiData.costs(shopOffer, costGroup.groupId(), 1)) {
                    if (!cost.enough()) return false;
                }
                return true;
            }
            return ShopPurchasePolicy.canAffordGroup(costGroup, player,
                    ShopUiData.unitPrices(shopOffer, costGroup.groupId()), 1);
        }

        private HBox optionRow(CostGroup costGroup, boolean selected, ShopOffer shopOffer, List<ShopComponentPanel> owned) {
            Player player = ShopUiData.player();
            Map<CostComponent, Double> prices = ShopUiData.unitPrices(shopOffer, costGroup.groupId());
            HBox row = new HBox();
            row.layout(s -> s.alignItems(Align.CENTER).justifyContent(Justify.SPACE_BETWEEN)
                    .widthPercent(100.0f).gap(6.0f));
            HBox left = new HBox();
            left.layout(s -> s.alignItems(Align.CENTER).gap(3.0f).flexNone());
            HBox check = new HBox();
            check.layout(s -> s.fixed(12.0f, 12.0f).alignItems(Align.CENTER).justifyContent(Justify.CENTER)
                    .flexNone());
            if (selected) {
                Label mark = new Label("✔");
                mark.color().setArgb(ShopTheme.GOLD_PRIMARY);
                check.addChild(mark);
            }
            left.addChild(check);
            List<CostEntry> entries = costGroup.costs();
            for (int j = 0; j < entries.size(); j++) {
                if (j > 0) left.addChild(plus());
                ShopComponentPanel view = costWidget(entries.get(j), prices);
                view.layout(s -> s.flexNone());
                owned.add(view);
                left.addChild(view);
            }
            row.addChild(left);
            if (player != null || ShopUiSamples.isSample(shopOffer)) {
                boolean ok = affordable(costGroup, shopOffer, player);
                Label status = new Label(ok ? "✓" : "✗");
                status.color().setArgb(ok ? ShopTheme.SUCCESS : ShopTheme.DANGER);
                row.addChild(status);
            }
            row.applyQueuedMutations();
            return row;
        }

        private void attachHint(List<CostGroup> groups, int index, ShopOffer shopOffer) {
            if (layer == null || trigger == null) return;
            VBox content = new VBox();
            content.spacing(3.0f);
            content.layout(s -> s.minWidth(100.0f).flexNone());
            Label title = new Label(I18n.get("shop.ui.purchase.payment_method"));
            title.color().setArgb(ShopTheme.TEXT_GOLD);
            content.addChild(title);
            for (int i = 0; i < groups.size(); i++) {
                boolean selected = i == index;
                Box card = new Box();
                ShopStyles.surface(card, selected ? ShopTheme.BG_CARD_HOVER : ShopTheme.BG_CARD,
                        selected ? ShopTheme.GOLD_PRIMARY : ShopTheme.BORDER_SLOT, ShopTheme.RADIUS_SLOT);
                card.layout(s -> s.minHeight(20.0f).widthPercent(100.0f).padding(6.0f, 3.0f).flexNone());
                card.addChild(optionRow(groups.get(i), selected, shopOffer, hintPanels));
                content.addChild(card);
            }
            content.applyQueuedMutations();
            hint = new ShopWidgetTooltip(trigger, content, () -> {
                for (ShopComponentPanel panel : hintPanels) panel.dispose();
                hintPanels.clear();
            });
            layer.addOverlay(hint);
            layer.applyQueuedMutations();
        }

        private void detachHint() {
            if (hint != null) {
                OverlayLayer at = overlayOf(hint.anchor());
                if (at == null) at = layer;
                if (at != null) at.removeOverlay(hint);
                hint.dispose();
                hint = null;
            }
            for (ShopComponentPanel panel : hintPanels) panel.dispose();
            hintPanels.clear();
        }

        private void openMenu(List<CostGroup> groups, int index, ShopOffer shopOffer) {
            if (layer == null || trigger == null) return;
            if (menu != null) {
                boolean open = menu.opened();
                closeMenu();
                if (open) return;
            }
            ContextMenu created = new ContextMenu();
            ShopStyles.surface(created, ShopTheme.BG_MODAL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
            created.closeOnOutsideClick(true);
            for (int i = 0; i < groups.size(); i++) {
                String id = groups.get(i).groupId();
                boolean selected = i == index;
                ShopCatalogElement.CostOptionButton option =
                        new ShopCatalogElement.CostOptionButton(optionRow(groups.get(i), selected, shopOffer, menuPanels));
                ShopStyles.surface(option, selected ? ShopTheme.BG_CARD_HOVER : ShopTheme.BG_CARD,
                        selected ? ShopTheme.GOLD_PRIMARY : ShopTheme.BORDER_SLOT, ShopTheme.RADIUS_SLOT);
                option.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
                option.pressedBackground().setArgb(ShopTheme.BG_CARD);
                option.focusRingVisible(false);
                option.textPadding(6.0f, 2.0f);
                option.layout(s -> s.minHeight(20.0f).minWidth(100.0f).flexNone().margin(1.0f, 0.0f));
                option.onClick(e -> {
                    closeMenu();
                    pick(id);
                });
                created.item(option);
            }
            for (ShopComponentPanel panel : menuPanels) panel.attachTooltips(layer);
            RectView at = trigger.layoutBounds();
            created.openAt(clickX >= 0 ? clickX : at.x(), clickY >= 0 ? clickY : at.y() + at.height() + 2.0f);
            clickX = -1.0f;
            clickY = -1.0f;
            layer.addOverlay(created);
            menu = created;
        }

        private void closeMenu() {
            for (ShopComponentPanel panel : menuPanels) {
                panel.attachTooltips(null);
                panel.dispose();
            }
            menuPanels.clear();
            if (menu != null) {
                try {
                    menu.close();
                } catch (RuntimeException ignored) {
                    // уже закрыто
                }
                if (layer != null) layer.removeOverlay(menu);
                menu = null;
            }
        }

        @Override
        public void dispose() {
            closeMenu();
            detachHint();
            super.dispose();
        }
    }
}
