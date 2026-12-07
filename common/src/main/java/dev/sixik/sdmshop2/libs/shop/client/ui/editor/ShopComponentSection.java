package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.config.constructors.ComponentConfigAccess;
import dev.sixik.sdmshop2.libs.shop.components.api.IComponentType;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.utils.McCompat;
import dev.sixik.unigui.api.event.PointerPressedEvent;
import dev.sixik.unigui.api.input.PointerButton;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.editor.ContextMenus;
import dev.sixik.unigui.editor.style.EditorIcons;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.editorkit.InspectorComponent;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Секция компонента товара в инспекторе: {@link InspectorComponent} из UniGUI Editor Toolkit
 * (шапка, сворачивание, перетаскивание внутри {@code EditorInspector}) с полями компонента и меню
 * действий (ПКМ / ⋯).
 */
public class ShopComponentSection extends InspectorComponent {

    private final ShopOffer offer;
    private final ShopComponent component;
    private final IComponentType<?> type;
    private final VBox bodyHost;

    public ShopComponentSection(ShopOffer offer, ShopComponent component) {
        this(offer, component, null, true);
    }

    public ShopComponentSection(
            ShopOffer offer, ShopComponent component, OverlayLayer overlayLayer) {
        this(offer, component, overlayLayer, true);
    }

    /**
     * @param offer           товар
     * @param component       компонент
     * @param overlayLayer    не используется: меню открываются в оверлее редактора; оставлен для совместимости
     * @param initialExpanded развернута ли секция
     */
    public ShopComponentSection(
            ShopOffer offer,
            ShopComponent component,
            OverlayLayer overlayLayer,
            boolean initialExpanded) {
        super(titleOf(component));
        this.offer = offer;
        this.component = component;
        this.type = component.getType();
        this.bodyHost = contentHost();

        toggleable(false);
        super.expanded(initialExpanded);

        ToolButton menuButton = new ToolButton(EditorIcons.MORE, "More");
        menuButton.onClick(
                e -> {
                    RectView b = menuButton.layoutBounds();
                    openContextMenu(b.x() + b.width() - 175.0f, b.y() + b.height() + 2.0f);
                });
        headerWidget(menuButton);
        if (ShopEditorState.get().canDeleteComponent(offer, component)) {
            headerWidget(ShopEditorIcons.closeButton(() -> ShopEditorState.get().removeComponent(offer, component)));
        }

        header().on(PointerPressedEvent.TYPE, this::openMenuOnSecondary);
        bodyHost.on(PointerPressedEvent.TYPE, this::openMenuOnSecondary);

        populateComponentProperties();
    }

    private static String titleOf(ShopComponent component) {
        IComponentType<?> type = component.getType();
        return type != null ? type.getId().toString() : component.getClass().getSimpleName();
    }

    private void openMenuOnSecondary(PointerPressedEvent event) {
        if (event.button() == PointerButton.SECONDARY) {
            openContextMenu(event.rootX(), event.rootY());
            event.cancel();
        }
    }

    public boolean isDraggable() {
        return !pinned();
    }

    public ShopComponent getComponent() {
        return component;
    }

    public ShopOffer getOffer() {
        return offer;
    }

    private void populateComponentProperties() {
        ObjectArrayList<ComponentConfigAccess.CachedField> fields;
        try {
            fields = ComponentConfigAccess.getCachedFields(component.getClass());
        } catch (Exception e) {
            Label errorLabel = new Label("Failed to load fields: " + e.getMessage());
            errorLabel.color().set(EditorStyles.AXIS_X);
            bodyHost.addChild(errorLabel);
            return;
        }

        if (fields == null || fields.isEmpty()) {
            Label noFields =
                    new Label(
                            type != null
                                    ? I18n.get("shop.ui.component_section.no_params", type.getId().getPath())
                                    : I18n.get("shop.ui.component_section.no_params_generic"));
            noFields.color().set(EditorStyles.TEXT_MUTED);
            noFields.layout(style -> style.height(EditorStyles.ROW_HEIGHT).margin(2.0f, 0.0f));
            bodyHost.addChild(noFields);
            return;
        }

        for (ComponentConfigAccess.CachedField field : fields) {
            try {
                Object currentValue = field.getter().invoke(component);
                String labelText = resolveFieldLabel(field.translationKey());

                Class<?> type = field.type();
                if (type == String.class) {
                    if (field.options() != null) {
                        List<String> options = resolveOptions(field.options().provider());
                        bodyHost.addChild(
                                ShopPropertyRows.optionsRow(
                                        labelText,
                                        (String) currentValue,
                                        options,
                                        field.options().allowCustom(),
                                        newVal -> updateFieldValue(field, newVal)));
                    } else {
                        bodyHost.addChild(
                                ShopPropertyRows.stringRow(
                                        labelText,
                                        (String) currentValue,
                                        newVal -> updateFieldValue(field, newVal)));
                    }
                } else if (type == ResourceLocation.class) {
                    if (field.options() != null) {
                        List<String> options = resolveOptions(field.options().provider());
                        String strVal = currentValue != null ? currentValue.toString() : "";
                        bodyHost.addChild(
                                ShopPropertyRows.optionsRow(
                                        labelText,
                                        strVal,
                                        options,
                                        field.options().allowCustom(),
                                        newVal ->
                                                updateFieldValue(
                                                        field, ResourceLocation.tryParse(newVal))));
                    } else {
                        String strVal = currentValue != null ? currentValue.toString() : "";
                        bodyHost.addChild(
                                ShopPropertyRows.stringRow(
                                        labelText,
                                        strVal,
                                        newVal ->
                                                updateFieldValue(
                                                        field, ResourceLocation.tryParse(newVal))));
                    }
                } else if (type == int.class || type == Integer.class) {
                    int val = currentValue != null ? ((Number) currentValue).intValue() : 0;
                    bodyHost.addChild(
                            ShopPropertyRows.numberRow(
                                    labelText,
                                    val,
                                    true,
                                    field.numberRange(),
                                    newVal -> updateFieldValue(field, (int) newVal)));
                } else if (type == long.class || type == Long.class) {
                    long val = currentValue != null ? ((Number) currentValue).longValue() : 0L;
                    bodyHost.addChild(
                            ShopPropertyRows.numberRow(
                                    labelText,
                                    val,
                                    true,
                                    field.numberRange(),
                                    newVal -> updateFieldValue(field, (long) newVal)));
                } else if (type == double.class || type == Double.class) {
                    double val = currentValue != null ? ((Number) currentValue).doubleValue() : 0.0;
                    bodyHost.addChild(
                            ShopPropertyRows.numberRow(
                                    labelText,
                                    val,
                                    false,
                                    field.numberRange(),
                                    newVal -> updateFieldValue(field, newVal)));
                } else if (type == float.class || type == Float.class) {
                    float val = currentValue != null ? ((Number) currentValue).floatValue() : 0.0f;
                    bodyHost.addChild(
                            ShopPropertyRows.numberRow(
                                    labelText,
                                    val,
                                    false,
                                    field.numberRange(),
                                    newVal -> updateFieldValue(field, (float) newVal)));
                } else if (type == boolean.class || type == Boolean.class) {
                    boolean val = currentValue != null && (Boolean) currentValue;
                    bodyHost.addChild(
                            ShopPropertyRows.booleanRow(
                                    labelText, val, newVal -> updateFieldValue(field, newVal)));
                } else if (type.isEnum()) {
                    bodyHost.addChild(
                            ShopPropertyRows.enumRow(
                                    labelText,
                                    (Enum<?>) currentValue,
                                    type,
                                    newVal -> updateFieldValue(field, newVal)));
                } else if (type == ItemStack.class) {
                    ItemStack val = currentValue instanceof ItemStack s ? s : ItemStack.EMPTY;
                    bodyHost.addChild(
                            ShopPropertyRows.itemStackRow(
                                    labelText, val, newVal -> updateFieldValue(field, newVal)));
                }
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }

    private void updateFieldValue(ComponentConfigAccess.CachedField field, Object newValue) {
        try {
            field.setter().invoke(component, newValue);
            ShopEditorState.get().markDirty();
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private List<String> resolveOptions(String provider) {
        List<String> list = new ArrayList<>();
        if ("sdm:catalog_ids".equals(provider)) {
            var shop = ShopEditorState.get().getDraftShop();
            if (shop != null && shop.getCategories() != null) {
                for (CatalogComponent cat : shop.getCategories().getCatalogsComponents()) {
                    if (cat.getId() != null && !cat.getId().isBlank()) {
                        list.add(cat.getId());
                    }
                }
            }
        } else if ("sdm:money_ids".equals(provider)) {
            for (ICurrency currency : SDMEconomyServiceClient.getAllCurrencies().values()) {
                if (!ShopEditorState.get().isCurrencyDeleted(currency.getId())) {
                    list.add(currency.getId().toString());
                }
            }
            if (ShopEditorState.get().getSession() != null) {
                for (dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft draft :
                        ShopEditorState.get().getSession().currencyDrafts()) {
                    if (draft.kind() != dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft.Kind.DELETE
                            && !list.contains(draft.id().toString())) {
                        list.add(draft.id().toString());
                    }
                }
            }
        }
        return list;
    }

    private String resolveFieldLabel(String key) {
        if (key == null || key.isBlank()) return "";
        if (McCompat.hasTranslation(key)) {
            return Component.translatable(key).getString();
        }
        int lastDot = key.lastIndexOf('.');
        return lastDot >= 0 ? key.substring(lastDot + 1) : key;
    }

    public boolean isExpanded() {
        return expanded();
    }

    @Override
    public ShopComponentSection expanded(boolean expanded) {
        super.expanded(expanded);
        return this;
    }

    @Override
    public ShopComponentSection onExpandChanged(Consumer<Boolean> listener) {
        super.onExpandChanged(listener == null ? value -> {
        } : listener);
        return this;
    }

    public void toggle() {
        expanded(!expanded());
    }

    public void openContextMenu(float x, float y) {
        int index = offer.indexOfComponent(component);
        int total = offer.getComponents().size();
        boolean canMoveUp = index > 0;
        boolean canMoveDown = index >= 0 && index < total - 1;
        boolean canDelete = ShopEditorState.get().canDeleteComponent(offer, component);
        ShopEditorMenus.open(
                x,
                y,
                List.of(
                        ContextMenus.Entry.of("Move Up", canMoveUp,
                                () -> ShopEditorState.get().moveComponent(offer, component, -1)),
                        ContextMenus.Entry.of("Move Down", canMoveDown,
                                () -> ShopEditorState.get().moveComponent(offer, component, 1)),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Duplicate Component",
                                () -> ShopEditorState.get().duplicateComponent(offer, component)),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Remove Component", canDelete,
                                () -> ShopEditorState.get().removeComponent(offer, component))));
    }
}
