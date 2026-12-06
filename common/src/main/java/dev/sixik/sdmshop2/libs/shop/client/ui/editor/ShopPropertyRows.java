package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.libs.shop.components.api.annotation.ComponentNumberRange;
import dev.sixik.sdmshop2.utils.McCompat;
import dev.sixik.unigui.api.event.EventPhase;
import dev.sixik.unigui.api.event.PointerEnteredEvent;
import dev.sixik.unigui.api.event.PointerExitedEvent;
import dev.sixik.unigui.api.event.PointerPressedEvent;
import dev.sixik.unigui.api.input.PointerButton;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.widget.CheckboxState;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.Checkbox;
import dev.sixik.unigui.widgets.interaction.ComboBox;
import dev.sixik.unigui.widgets.interaction.NumberField;
import dev.sixik.unigui.widgets.interaction.TextInput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/**
 * Фабрика строк свойств инспектора магазина. Строки собираются через {@link EditorStyles#propertyRow}
 * и стили полей UniGUI Editor Toolkit; своё здесь только поле выбора предмета.
 */
public final class ShopPropertyRows {

    public static final float ROW_HEIGHT = EditorStyles.ROW_HEIGHT;
    public static final float LABEL_WIDTH = EditorStyles.LABEL_WIDTH;

    private ShopPropertyRows() {
    }

    public static Label label(String text) {
        Label label = EditorStyles.label(text != null ? text : "");
        label.layout(style -> style.flexNone());
        return label;
    }

    /**
     * Строка свойства тулкита: подпись фиксированной ширины и поле на всю оставшуюся ширину.
     */
    private static HBox row(String labelText, Widget field) {
        HBox row = EditorStyles.propertyRow(labelText != null ? labelText : "", field);
        row.layout(style -> style.alignItems(Align.CENTER).flexGrow(0.0f));
        return row;
    }

    public static void styleTextInput(TextInput input) {
        EditorStyles.styleTextInput(input);
    }

    public static void styleNumberField(NumberField field) {
        EditorStyles.styleNumberField(field);
    }

    public static void styleCheckbox(Checkbox checkbox) {
        EditorStyles.styleCheckbox(checkbox);
    }

    public static void styleComboBox(ComboBox combo) {
        EditorStyles.styleComboBox(combo);
    }

    /**
     * Строка ввода строки (String / ResourceLocation).
     */
    public static HBox stringRow(String labelText, String initialValue, Consumer<String> onChange) {
        TextInput input = EditorStyles.textField(initialValue);
        input.layout(
                style -> style.height(ROW_HEIGHT).flexGrow(1.0f).flexShrink(1.0f).minWidth(0.0f));
        if (onChange != null) {
            input.onTextChanged(event -> onChange.accept(event.newText()));
        }

        return row(labelText, input);
    }

    /**
     * Строка ввода числа (int, long, double, float).
     */
    public static HBox numberRow(
            String labelText,
            double initialValue,
            boolean isInteger,
            @Nullable ComponentNumberRange range,
            DoubleConsumer onChange) {
        NumberField field = new NumberField();
        styleNumberField(field);
        field.value(initialValue);
        if (range != null) {
            double min = isInteger ? range.intMin() : range.doubleMin();
            double max = isInteger ? range.intMax() : range.doubleMax();
            field.range(min, max);
        }
        field.step(isInteger ? 1.0 : 0.1);
        field.layout(
                style -> style.height(ROW_HEIGHT).flexGrow(1.0f).flexShrink(1.0f).minWidth(0.0f));

        if (onChange != null) {
            field.onValueChanged(event -> onChange.accept(event.newValue()));
        }

        return row(labelText, field);
    }

    /**
     * Строка переключателя Boolean (Checkbox).
     */
    public static HBox booleanRow(String labelText, boolean checked, Consumer<Boolean> onChange) {
        Checkbox checkbox = new Checkbox();
        styleCheckbox(checkbox);
        checkbox.checked(checked);
        checkbox.layout(style -> style.size(14.0f, ROW_HEIGHT).alignSelf(Align.CENTER).flexNone());

        if (onChange != null) {
            checkbox.onStateChanged(
                    event -> onChange.accept(event.newState() == CheckboxState.CHECKED));
        }

        HBox row = row(labelText, checkbox);
        // Флажок не растягивается на всю строку, в отличие от остальных полей.
        checkbox.layout(style -> style.flexGrow(0.0f).flexShrink(0.0f));
        return row;
    }

    /**
     * Строка перечисления Enum (ComboBox).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HBox enumRow(
            String labelText, Enum<?> current, Class<?> enumClass, Consumer<Object> onChange) {
        Object[] constants = enumClass.getEnumConstants();
        List<String> names = new ArrayList<>();
        int selectedIndex = 0;
        if (constants != null) {
            for (int i = 0; i < constants.length; i++) {
                Enum<?> c = (Enum<?>) constants[i];
                names.add(c.name());
                if (c == current
                        || (current != null && c.name().equalsIgnoreCase(current.name()))) {
                    selectedIndex = i;
                }
            }
        }

        ComboBox combo = EditorStyles.combo();
        combo.items(names);
        combo.selectedIndex(selectedIndex);
        EditorStyles.restyle(combo);
        combo.layout(
                style -> style.height(ROW_HEIGHT).flexGrow(1.0f).flexShrink(1.0f).minWidth(0.0f));

        if (onChange != null && constants != null) {
            combo.onSelectionChanged(
                    event -> {
                        int idx = combo.selectedIndex();
                        if (idx >= 0 && idx < constants.length) {
                            onChange.accept(constants[idx]);
                        }
                    });
        }

        return row(labelText, combo);
    }

    /**
     * Строка выбора ItemStack: превью слота + текстовый ввод ID предмета. Нажатие на слот открывает
     * модальное окно ShopItemPickerModal для выбора предмета из реестра или инвентаря. Поле
     * количества отключено по требованию пользователя.
     */
    public static HBox itemStackRow(
            String labelText, ItemStack stack, Consumer<ItemStack> onChange) {
        HBox row = new HBox();
        row.spacing(6.0f);
        row.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(24.0f)
                                .alignItems(Align.CENTER)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        row.addChild(label(labelText));

        final ItemStack currentStack = stack != null ? stack : ItemStack.EMPTY;
        ShopItemWidget slot = new ShopItemWidget(currentStack, 16.0f).asSlot(20.0f, 20.0f);
        slot.background().set(EditorStyles.BG_INPUT);
        slot.borderColor().set(EditorStyles.BORDER_INPUT);
        slot.borderWidth(1.0f);
        slot.radius(2.0f);
        slot.layout(style -> style.fixed(20.0f, 20.0f).flexNone());

        slot.on(
                PointerEnteredEvent.TYPE,
                event -> {
                    slot.borderColor().set(EditorStyles.BORDER_INPUT_FOCUS);
                    slot.borderWidth(1.5f);
                });
        slot.on(
                PointerExitedEvent.TYPE,
                event -> {
                    slot.borderColor().set(EditorStyles.BORDER_INPUT);
                    slot.borderWidth(1.0f);
                });

        String idStr = BuiltInRegistries.ITEM.getKey(currentStack.getItem()).toString();
        TextInput idInput = new TextInput(idStr);
        styleTextInput(idInput);
        idInput.layout(
                style -> style.height(ROW_HEIGHT).flexGrow(1.0f).flexShrink(1.0f).minWidth(0.0f));

        final boolean[] updatingFromPicker = new boolean[]{false};

        slot.on(
                PointerPressedEvent.TYPE,
                event -> {
                    if (event.phase() == EventPhase.CAPTURE) return;
                    if (event.button() != PointerButton.PRIMARY) return;
                    event.cancel();
                    OverlayLayer overlay = findOverlayLayer(slot);
                    if (overlay != null) {
                        for (Widget w : overlay.children()) {
                            if (w instanceof ShopItemPickerModal) return;
                        }
                        overlay.addOverlay(
                                new ShopItemPickerModal(
                                        slot.item(),
                                        newStack -> {
                                            ItemStack picked =
                                                    newStack != null ? newStack : ItemStack.EMPTY;
                                            slot.item(picked);
                                            ResourceLocation id =
                                                    BuiltInRegistries.ITEM.getKey(picked.getItem());
                                            updatingFromPicker[0] = true;
                                            try {
                                                idInput.text(
                                                        id != null && !picked.isEmpty()
                                                                ? id.toString()
                                                                : "minecraft:air");
                                            } finally {
                                                updatingFromPicker[0] = false;
                                            }
                                            if (onChange != null) {
                                                onChange.accept(picked);
                                            }
                                        }));
                    }
                });

        idInput.onTextChanged(
                event -> {
                    if (updatingFromPicker[0]) return;
                    try {
                        String text = event.newText() != null ? event.newText().trim() : "";
                        if (text.isEmpty()
                                || "minecraft:air".equalsIgnoreCase(text)
                                || "air".equalsIgnoreCase(text)) {
                            slot.item(ItemStack.EMPTY);
                            if (onChange != null) {
                                onChange.accept(ItemStack.EMPTY);
                            }
                            return;
                        }
                        ResourceLocation id = ResourceLocation.tryParse(text);
                        Item item = id != null ? McCompat.item(id) : Items.AIR;
                        if (item != null && item != Items.AIR) {
                            ItemStack newStack = new ItemStack(item, 1);
                            slot.item(newStack);
                            if (onChange != null) {
                                onChange.accept(newStack);
                            }
                        }
                    } catch (Exception ignored) {
                    }
                });

        row.addChild(slot);
        row.addChild(idInput);
        return row;
    }

    public static OverlayLayer findOverlayLayer(Widget start) {
        OverlayLayer overlay = ShopEditorScreen.getActiveOverlay();
        if (overlay != null) return overlay;
        overlay = ShopScreenController.getActiveOverlay();
        if (overlay != null) return overlay;
        Widget current = start;
        while (current != null) {
            if (current instanceof OverlayLayer layer) return layer;
            current = current.parent();
        }
        return null;
    }

    /**
     * Строка вариантов (options) через выпадающий ComboBox или ввод строки.
     */
    public static HBox optionsRow(
            String labelText,
            String initialValue,
            List<String> options,
            boolean allowCustom,
            Consumer<String> onChange) {
        if (options != null && !options.isEmpty()) {
            int selectedIdx = Math.max(0, options.indexOf(initialValue));
            ComboBox combo = EditorStyles.combo();
            combo.items(options);
            combo.selectedIndex(selectedIdx);
            EditorStyles.restyle(combo);
            combo.layout(
                    style ->
                            style.height(ROW_HEIGHT)
                                    .flexGrow(1.0f)
                                    .flexShrink(1.0f)
                                    .minWidth(0.0f));

            if (onChange != null) {
                combo.onSelectionChanged(
                        event -> {
                            String selected = combo.selectedItem();
                            if (selected != null) {
                                onChange.accept(selected);
                            }
                        });
            }

            return row(labelText, combo);
        } else {
            TextInput input = EditorStyles.textField(initialValue);
            input.layout(
                    style ->
                            style.height(ROW_HEIGHT)
                                    .flexGrow(1.0f)
                                    .flexShrink(1.0f)
                                    .minWidth(0.0f));
            if (onChange != null) {
                input.onTextChanged(event -> onChange.accept(event.newText()));
            }
            return row(labelText, input);
        }
    }
}
