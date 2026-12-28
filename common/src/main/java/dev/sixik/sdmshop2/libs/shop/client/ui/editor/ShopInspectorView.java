package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiSubscription;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.text.TextOverflowMode;
import dev.sixik.unigui.editor.style.EditorIcons;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.editor.style.FlatField;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.editorkit.EditorInspector;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.CanvasWidget;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.ComboBox;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Панель Inspector в стиле Unity Dark Inspector (1 в 1 с редактором Unity). Отображает свойства и
 * компоненты выбранного объекта (ShopOffer, CatalogComponent, CurrencyDraft).
 */
public class ShopInspectorView extends LinearBox {
    /**
     * Editor notification registration released with this view.
     */
    private final ShopUiSubscription stateSubscription;
    private final VBox scrollContent = new VBox();
    private final OverlayLayer overlayLayer;
    private final Map<ShopComponent, Boolean> componentExpandedState = new WeakHashMap<>();
    private final ScrollView scrollView;
    private Object lastTarget;
    private float pendingScrollY = -1.0f;
    private boolean selfUpdating = false;
    /**
     * Контейнер секций компонентов текущего товара: даёт перетаскивание и порядок компонентов.
     */
    private EditorInspector<ShopOffer> componentInspector;
    public ShopInspectorView(OverlayLayer overlayLayer) {
        super(Orientation.VERTICAL);
        this.overlayLayer = overlayLayer;
        spacing(0.0f);
        themeEnabled(false);
        backgroundVisible(true);
        background().set(EditorStyles.BG_WINDOW);
        layout(style -> style.sizePercent(100.0f, 100.0f).flexGrow(1.0f).flexShrink(1.0f));

        scrollContent.spacing(0.0f);
        scrollContent.themeEnabled(false);
        scrollContent.backgroundVisible(true);
        scrollContent.background().set(EditorStyles.BG_WINDOW);
        scrollContent.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(0.0f, 0.0f, 0.0f, 16.0f)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        this.scrollView = new ScrollView(scrollContent);
        EditorStyles.styleScroll(this.scrollView);
        // styleScroll включает overlay-полосы поверх контента; резервируем под полосу отдельную колонку.
        this.scrollView.overlayScrollBars(false);
        this.scrollView.layout(
                style ->
                        style.sizePercent(100.0f, 100.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f));
        addChild(this.scrollView);

        stateSubscription = ShopEditorState.get().subscribe(this::refreshInspector);
        refreshInspector();
    }

    /**
     * Кнопка удаления объекта в шапке инспектора.
     */
    private static ToolButton deleteButton(Runnable action) {
        ToolButton button =
                new ToolButton(EditorIcons.CLEAR, I18n.get("shop.ui.common.delete"), ToolButton.Variant.SOLID);
        button.iconColor(EditorStyles.ERROR_RED);
        button.layout(style -> style.height(18.0f).flexNone());
        button.onClick(e -> action.run());
        return button;
    }

    private static OverlayLayer findOverlayLayer(dev.sixik.unigui.api.widget.Widget start) {
        dev.sixik.unigui.api.widget.Widget current = start;
        while (current != null) {
            if (current instanceof OverlayLayer layer) return layer;
            current = current.parent();
        }
        return null;
    }

    /**
     * Releases editor notifications before disposing child widgets.
     */
    @Override
    public void dispose() {
        stateSubscription.close();
        if (componentInspector != null) componentInspector.close();
        super.dispose();
    }

    public void refreshInspector() {
        if (selfUpdating) return;
        float prevScrollY = scrollView != null ? scrollView.scrollY() : 0.0f;
        Object target = ShopEditorState.get().getSelectedTarget();
        boolean sameTarget = Objects.equals(target, lastTarget);
        lastTarget = target;

        if (componentInspector != null) {
            componentInspector.close();
            componentInspector = null;
        }
        scrollContent.clearChildren();

        if (target instanceof ShopOffer offer) {
            buildOfferInspector(offer);
        } else if (target instanceof CatalogComponent category) {
            buildCategoryInspector(category);
        } else if (target instanceof CurrencyDraft currency) {
            buildCurrencyDraftInspector(currency);
        } else if (target instanceof ICurrency currency) {
            buildCurrencyInspector(currency);
        } else {
            buildEmptyPlaceholder();
        }

        if (sameTarget && scrollView != null && prevScrollY > 0.0f) {
            scrollView.scrollTo(0.0f, prevScrollY);
            pendingScrollY = prevScrollY;
        } else {
            pendingScrollY = -1.0f;
        }
    }

    @Override
    public void tick(FrameContext context) {
        super.tick(context);
        if (pendingScrollY >= 0.0f && scrollView != null) {
            scrollView.scrollTo(0.0f, pendingScrollY);
            pendingScrollY = -1.0f;
        }
    }

    private void buildOfferInspector(ShopOffer offer) {
        // --- 1. Шапка объекта в стиле Unity Inspector ---
        VBox goHeader = new VBox();
        goHeader.spacing(4.0f);
        goHeader.themeEnabled(false);
        goHeader.backgroundVisible(true);
        goHeader.background().set(EditorStyles.BG_WINDOW);
        goHeader.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(8.0f, 6.0f, 8.0f, 6.0f)
                                .overflowX(Overflow.HIDDEN)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        HBox topRow = new HBox();
        topRow.spacing(6.0f);
        topRow.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(20.0f)
                                .alignItems(Align.CENTER)
                                .overflowX(Overflow.HIDDEN)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        topRow.addChild(ShopEditorIcons.typeIcon(ShopEditorIcons.ShopObjectType.OFFER, 16.0f));

        // Имя товара правится на месте и применяется по Enter или при потере фокуса.
        NameComponent nameComp = offer.getComponent(NameComponent.class).orElse(null);
        String nameStr = nameComp != null ? nameComp.getName() : "Unnamed Offer";
        FlatField nameInput =
                new FlatField(
                        nameStr,
                        newName -> {
                            if (nameComp != null) {
                                try {
                                    var f = NameComponent.class.getDeclaredField("name");
                                    f.setAccessible(true);
                                    f.set(nameComp, newName);
                                } catch (Exception ignored) {
                                }
                            } else {
                                offer.addComponent(new NameComponent(newName));
                            }
                            selfUpdating = true;
                            try {
                                ShopEditorState.get().markDirty();
                            } finally {
                                selfUpdating = false;
                            }
                        })
                        .boxed();
        topRow.addChild(nameInput);

        topRow.addChild(deleteButton(() -> ShopEditorState.get().deleteOffer(offer)));

        goHeader.addChild(topRow);

        // Строка Tag / Layer
        HBox metaRow = new HBox();
        metaRow.spacing(8.0f);
        metaRow.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(16.0f)
                                .alignItems(Align.CENTER)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        Label tagLbl = new Label(I18n.get("shop.ui.inspector.tag_offer"));
        tagLbl.color().set(EditorStyles.TEXT_MUTED);
        Label uuidLbl = new Label(I18n.get("shop.ui.inspector.uuid", offer.getUUID().toString().substring(0, 8)));
        uuidLbl.color().set(EditorStyles.TEXT_MUTED);

        metaRow.addChild(tagLbl);
        metaRow.addChild(uuidLbl);
        goHeader.addChild(metaRow);

        scrollContent.addChild(goHeader);
        scrollContent.addChild(EditorStyles.separatorLine());

        // --- 2. Секции компонентов: EditorInspector тулкита перетаскивает их за шапку ---
        EditorInspector<ShopOffer> inspector = new EditorInspector<>();
        componentInspector = inspector;
        VBox componentsHost = inspector.content();
        componentsHost.spacing(0.0f);
        componentsHost.layout(style -> style.widthPercent(100.0f).flexGrow(0.0f).flexShrink(0.0f));

        int index = 0;
        for (ShopComponent component : offer.getComponents()) {
            boolean isExp = componentExpandedState.getOrDefault(component, true);
            ShopComponentSection section = new ShopComponentSection(offer, component, overlayLayer, isExp);
            section.onExpandChanged(exp -> componentExpandedState.put(component, exp));
            inspector.insertComponent(index++, section);
        }

        inspector.onComponentMoved(
                move -> {
                    if (move.component() instanceof ShopComponentSection section) {
                        ShopEditorState.get()
                                .moveComponentToIndex(offer, section.getComponent(), move.toIndex());
                    }
                });

        scrollContent.addChild(componentsHost);

        // --- 3. Большая кнопка «Add Component» внизу ---
        VBox addCompHost = new VBox();
        addCompHost.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(12.0f, 0.0f, 12.0f, 0.0f)
                                .alignItems(Align.CENTER)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        ToolButton addCompBtn =
                new ToolButton(EditorIcons.PLUS, I18n.get("shop.ui.inspector.add_component"), ToolButton.Variant.SOLID);
        addCompBtn.layout(style -> style.width(200.0f).height(24.0f));
        addCompBtn.onClick(
                event -> {
                    openComponentPicker(offer);
                });

        addCompHost.addChild(addCompBtn);
        scrollContent.addChild(addCompHost);
    }

    private void openComponentPicker(ShopOffer offer) {
        OverlayLayer targetOverlay = overlayLayer != null ? overlayLayer : ShopEditorScreen.getActiveOverlay();
        if (targetOverlay == null) targetOverlay = findOverlayLayer(this);
        if (targetOverlay != null) {
            for (dev.sixik.unigui.api.widget.Widget w : targetOverlay.children()) {
                if (w instanceof ShopComponentPickerModal) return;
            }
            targetOverlay.addOverlay(new ShopComponentPickerModal(offer));
        }
    }

    private void buildCategoryInspector(CatalogComponent category) {
        VBox header = new VBox();
        header.spacing(4.0f);
        header.themeEnabled(false);
        header.backgroundVisible(true);
        header.background().set(EditorStyles.BG_WINDOW);
        header.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(8.0f, 6.0f)
                                .flexNone()
                                .overflowX(Overflow.HIDDEN));

        HBox topRow = new HBox();
        topRow.spacing(6.0f);
        topRow.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(20.0f)
                                .alignItems(Align.CENTER)
                                .overflowX(Overflow.HIDDEN));

        CanvasWidget icon = ShopEditorIcons.typeIcon(ShopEditorIcons.ShopObjectType.CATEGORY, 14.0f);
        topRow.addChild(icon);

        String catId =
                category.getId() != null && !category.getId().isBlank()
                        ? category.getId()
                        : "unnamed";
        Label title = new Label(I18n.get("shop.ui.inspector.category", catId));
        title.color().set(EditorStyles.TEXT_BOLD);
        title.overflowMode(TextOverflowMode.MARQUEE_ON_HOVER);
        title.layout(s -> s.height(18.0f).expand().margin(0.0f, 0.0f, 4.0f, 0.0f));
        topRow.addChild(title);

        topRow.addChild(deleteButton(() -> ShopEditorState.get().deleteCategory(category)));

        header.addChild(topRow);
        scrollContent.addChild(header);
        scrollContent.addChild(EditorStyles.separatorLine());

        VBox props = new VBox();
        props.spacing(3.0f);
        props.themeEnabled(false);
        props.backgroundVisible(false);
        props.borderVisible(false);
        props.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(8.0f, 4.0f, 8.0f, 4.0f)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f)
                                .overflowX(Overflow.HIDDEN));

        props.addChild(
                ShopPropertyRows.stringRow(
                        "Category ID",
                        category.getId(),
                        id -> {
                            category.setId(id);
                            title.text(
                                    I18n.get("shop.ui.inspector.category", (id != null && !id.isBlank() ? id : I18n.get("shop.ui.inspector.unnamed"))));
                            selfUpdating = true;
                            try {
                                ShopEditorState.get().markDirty();
                            } finally {
                                selfUpdating = false;
                            }
                        }));

        props.addChild(
                ShopPropertyRows.numberRow(
                        "Order",
                        category.getOrder(),
                        true,
                        null,
                        val -> {
                            category.setOrder((int) val);
                            selfUpdating = true;
                            try {
                                ShopEditorState.get().markDirty();
                            } finally {
                                selfUpdating = false;
                            }
                        }));

        props.addChild(
                ShopPropertyRows.enumRow(
                        "Icon Type",
                        category.getIconType(),
                        CatalogComponent.IconType.class,
                        val -> {
                            category.setIconType((CatalogComponent.IconType) val);
                            ShopEditorState.get().markDirty();
                            refreshInspector();
                        }));

        if (category.getIconType() == CatalogComponent.IconType.ITEM) {
            props.addChild(
                    ShopPropertyRows.itemStackRow(
                            "Icon Item",
                            category.getIconItem(),
                            item -> {
                                category.setIconItem(item);
                                selfUpdating = true;
                                try {
                                    ShopEditorState.get().markDirty();
                                } finally {
                                    selfUpdating = false;
                                }
                            }));
        } else if (category.getIconType() == CatalogComponent.IconType.TEXTURE) {
            props.addChild(
                    ShopPropertyRows.stringRow(
                            "Icon Texture",
                            category.getIconTexture() != null
                                    ? category.getIconTexture().toString()
                                    : "",
                            tex -> {
                                category.setIconTexture(
                                        net.minecraft.resources.ResourceLocation.tryParse(tex));
                                selfUpdating = true;
                                try {
                                    ShopEditorState.get().markDirty();
                                } finally {
                                    selfUpdating = false;
                                }
                            }));
        }

        scrollContent.addChild(props);
    }

    private void buildCurrencyDraftInspector(CurrencyDraft initialCurrency) {
        final ResourceLocation[] currentId = new ResourceLocation[]{initialCurrency.id()};
        CurrencyDraft currency = ShopEditorState.get().findCurrencyDraft(currentId[0]);
        if (currency == null) currency = initialCurrency;

        VBox header = new VBox();
        header.spacing(4.0f);
        header.themeEnabled(false);
        header.backgroundVisible(true);
        header.background().set(EditorStyles.BG_WINDOW);
        header.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(8.0f, 6.0f)
                                .flexNone()
                                .overflowX(Overflow.HIDDEN));

        HBox topRow = new HBox();
        topRow.spacing(6.0f);
        topRow.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(20.0f)
                                .alignItems(Align.CENTER)
                                .overflowX(Overflow.HIDDEN));

        CanvasWidget icon = ShopEditorIcons.typeIcon(ShopEditorIcons.ShopObjectType.CURRENCY, 14.0f);
        topRow.addChild(icon);

        String currName =
                currency.displayName() != null && !currency.displayName().isBlank()
                        ? currency.displayName()
                        : (currency.id() != null ? currency.id().toString() : "Draft");
        Label title = new Label(I18n.get("shop.ui.inspector.currency", currName));
        title.color().set(EditorStyles.TEXT_BOLD);
        title.overflowMode(TextOverflowMode.MARQUEE_ON_HOVER);
        title.layout(s -> s.height(18.0f).expand().margin(0.0f, 0.0f, 4.0f, 0.0f));
        topRow.addChild(title);

        boolean isDefault = ShopEditorState.get().isDefaultCurrency(currency.id());
        if (!isDefault) {
            topRow.addChild(
                    deleteButton(
                            () -> {
                                CurrencyDraft cur = ShopEditorState.get().findCurrencyDraft(currentId[0]);
                                if (cur != null) {
                                    ShopEditorState.get().deleteCurrency(cur);
                                }
                            }));
        }

        header.addChild(topRow);
        scrollContent.addChild(header);
        scrollContent.addChild(EditorStyles.separatorLine());

        VBox props = new VBox();
        props.spacing(3.0f);
        props.themeEnabled(false);
        props.backgroundVisible(false);
        props.borderVisible(false);
        props.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(8.0f, 4.0f, 8.0f, 4.0f)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f)
                                .overflowX(Overflow.HIDDEN));

        boolean existsOnServer =
                dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient.getAllCurrencies()
                        .containsKey(currency.id());
        if (existsOnServer) {
            props.addChild(
                    ShopPropertyRows.stringRow("Currency ID", currency.id().toString(), null));
        } else {
            props.addChild(
                    ShopPropertyRows.stringRow(
                            "Currency ID",
                            currency.id().toString(),
                            newIdStr -> {
                                ResourceLocation newId = ResourceLocation.tryParse(newIdStr);
                                if (newId != null && !newId.equals(currentId[0])) {
                                    CurrencyDraft cur =
                                            ShopEditorState.get().findCurrencyDraft(currentId[0]);
                                    if (cur != null) {
                                        CurrencyDraft updated =
                                                new CurrencyDraft(
                                                        newId,
                                                        cur.kind(),
                                                        cur.displayName(),
                                                        cur.iconText(),
                                                        cur.itemStack(),
                                                        cur.iconTexture());
                                        currentId[0] = newId;
                                        selfUpdating = true;
                                        try {
                                            ShopEditorState.get().updateCurrencyDraft(cur, updated);
                                        } finally {
                                            selfUpdating = false;
                                        }
                                    }
                                }
                            }));
        }

        props.addChild(
                ShopPropertyRows.stringRow(
                        "Display Name",
                        currency.displayName(),
                        newName -> {
                            CurrencyDraft cur =
                                    ShopEditorState.get().findCurrencyDraft(currentId[0]);
                            if (cur != null) {
                                CurrencyDraft updated =
                                        new CurrencyDraft(
                                                cur.id(),
                                                cur.kind(),
                                                newName,
                                                cur.iconText(),
                                                cur.itemStack(),
                                                cur.iconTexture());
                                selfUpdating = true;
                                try {
                                    ShopEditorState.get().updateCurrencyDraft(cur, updated);
                                } finally {
                                    selfUpdating = false;
                                }
                                title.text(
                                        "Currency: "
                                                + (newName != null && !newName.isBlank()
                                                ? newName
                                                : cur.id().toString()));
                            }
                        }));

        HBox typeRow = new HBox();
        typeRow.spacing(6.0f);
        typeRow.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(ShopPropertyRows.ROW_HEIGHT)
                                .alignItems(Align.CENTER)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));
        typeRow.addChild(ShopPropertyRows.label(I18n.get("shop.ui.inspector.type")));
        ComboBox combo = new ComboBox();
        combo.items(List.of("TEXT", "ITEM", "TEXTURE"));
        int selectedTypeIdx = 0;
        if (currency.kind() == CurrencyDraft.Kind.ITEM) selectedTypeIdx = 1;
        else if (currency.kind() == CurrencyDraft.Kind.TEXTURE) selectedTypeIdx = 2;
        combo.selectedIndex(selectedTypeIdx);
        EditorStyles.styleComboBox(combo);
        combo.layout(
                style ->
                        style.height(ShopPropertyRows.ROW_HEIGHT)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f)
                                .minWidth(0.0f));
        combo.onSelectionChanged(
                e -> {
                    CurrencyDraft cur = ShopEditorState.get().findCurrencyDraft(currentId[0]);
                    if (cur != null) {
                        CurrencyDraft.Kind newKind =
                                switch (combo.selectedIndex()) {
                                    case 1 -> CurrencyDraft.Kind.ITEM;
                                    case 2 -> CurrencyDraft.Kind.TEXTURE;
                                    default -> CurrencyDraft.Kind.TEXT;
                                };
                        if (newKind != cur.kind()) {
                            CurrencyDraft updated =
                                    new CurrencyDraft(
                                            cur.id(),
                                            newKind,
                                            cur.displayName(),
                                            cur.iconText(),
                                            cur.itemStack(),
                                            cur.iconTexture());
                            ShopEditorState.get().updateCurrencyDraft(cur, updated);
                            refreshInspector();
                        }
                    }
                });
        typeRow.addChild(combo);
        props.addChild(typeRow);

        if (currency.kind() == CurrencyDraft.Kind.ITEM) {
            props.addChild(
                    ShopPropertyRows.itemStackRow(
                            "Icon Item",
                            currency.itemStack(),
                            stack -> {
                                CurrencyDraft cur =
                                        ShopEditorState.get().findCurrencyDraft(currentId[0]);
                                if (cur != null) {
                                    CurrencyDraft updated =
                                            new CurrencyDraft(
                                                    cur.id(),
                                                    cur.kind(),
                                                    cur.displayName(),
                                                    cur.iconText(),
                                                    stack,
                                                    cur.iconTexture());
                                    selfUpdating = true;
                                    try {
                                        ShopEditorState.get().updateCurrencyDraft(cur, updated);
                                    } finally {
                                        selfUpdating = false;
                                    }
                                }
                            }));
        } else if (currency.kind() == CurrencyDraft.Kind.TEXTURE) {
            props.addChild(
                    ShopPropertyRows.stringRow(
                            "Icon Texture",
                            currency.iconTexture() != null ? currency.iconTexture().toString() : "",
                            texStr -> {
                                ResourceLocation texLoc =
                                        (texStr == null || texStr.isBlank())
                                                ? null
                                                : ResourceLocation.tryParse(texStr.trim());
                                CurrencyDraft cur =
                                        ShopEditorState.get().findCurrencyDraft(currentId[0]);
                                if (cur != null) {
                                    CurrencyDraft updated =
                                            new CurrencyDraft(
                                                    cur.id(),
                                                    cur.kind(),
                                                    cur.displayName(),
                                                    cur.iconText(),
                                                    cur.itemStack(),
                                                    texLoc);
                                    selfUpdating = true;
                                    try {
                                        ShopEditorState.get().updateCurrencyDraft(cur, updated);
                                    } finally {
                                        selfUpdating = false;
                                    }
                                }
                            }));
        } else {
            props.addChild(
                    ShopPropertyRows.stringRow(
                            "Icon Symbol",
                            currency.iconText(),
                            sym -> {
                                CurrencyDraft cur =
                                        ShopEditorState.get().findCurrencyDraft(currentId[0]);
                                if (cur != null) {
                                    CurrencyDraft updated =
                                            new CurrencyDraft(
                                                    cur.id(),
                                                    cur.kind(),
                                                    cur.displayName(),
                                                    sym,
                                                    cur.itemStack(),
                                                    cur.iconTexture());
                                    selfUpdating = true;
                                    try {
                                        ShopEditorState.get().updateCurrencyDraft(cur, updated);
                                    } finally {
                                        selfUpdating = false;
                                    }
                                }
                            }));
        }

        scrollContent.addChild(props);
    }

    private void buildCurrencyInspector(ICurrency currency) {
        CurrencyDraft draft = ShopEditorState.get().getOrCreateCurrencyDraft(currency);
        if (draft != null) {
            buildCurrencyDraftInspector(draft);
            return;
        }
        buildEmptyPlaceholder();
    }

    private void buildEmptyPlaceholder() {
        VBox emptyBox = new VBox();
        emptyBox.layout(
                style -> style.widthPercent(100.0f).padding(40.0f, 10.0f).alignItems(Align.CENTER));

        Label label = new Label(I18n.get("shop.ui.inspector.empty.line1"));
        label.color().set(EditorStyles.TEXT_MUTED);
        Label subLabel = new Label(I18n.get("shop.ui.inspector.empty.line2"));
        subLabel.color().set(EditorStyles.TEXT_MUTED);

        emptyBox.addChild(label);
        emptyBox.addChild(subLabel);
        scrollContent.addChild(emptyBox);
    }
}
