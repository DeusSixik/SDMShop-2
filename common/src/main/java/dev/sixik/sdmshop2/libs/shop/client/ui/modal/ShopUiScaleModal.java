package dev.sixik.sdmshop2.libs.shop.client.ui.modal;

import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopUiScale;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopPropertyRows;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiScreen;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.event.Event;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.LayoutContext;
import dev.sixik.unigui.api.layout.PositionType;
import dev.sixik.unigui.api.math.MutableRect;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayHostAware;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.Checkbox;
import dev.sixik.unigui.widgets.interaction.Slider;
import net.minecraft.client.resources.language.I18n;

import java.util.Locale;

/**
 * Окно настройки масштаба магазина: ползунок множителя поверх GUI Scale Minecraft.
 * <p>
 * Пока ползунок тянут, меняется только подпись; масштаб применяется, когда кнопку мыши отпустили.
 * Иначе окно перестраивалось бы под курсором на каждом шаге и ползунок «убегал» бы из-под мыши.
 */
public class ShopUiScaleModal extends Box implements OverlayHostAware {

    private static final float MODAL_WIDTH = 300.0f;
    private static final float MODAL_HEIGHT = 186.0f;

    private final VBox window = new VBox();
    private final Label valueLabel = new Label("");
    private final Label hintLabel = new Label("");
    private final ScaleSlider slider = new ScaleSlider();

    public ShopUiScaleModal() {
        themeEnabled(false);
        boxVisualEnabled(true);
        backgroundVisible(true);
        background().setArgb(0x99000000);
        layout(style -> style.position(PositionType.ABSOLUTE).inset(0.0f).fill());

        buildWindow();
        showValue(ShopUiScale.get());
    }

    @Override
    public void measure(LayoutContext context) {
        super.measure(context);
        window.measure(new LayoutContext(MODAL_WIDTH, MODAL_HEIGHT));
    }

    @Override
    public void arrangeInHost(RectView hostBounds) {
        this.arrange(hostBounds);
        float modalX = hostBounds.x() + (hostBounds.width() - MODAL_WIDTH) * 0.5f;
        float modalY = hostBounds.y() + (hostBounds.height() - MODAL_HEIGHT) * 0.5f;
        window.layout(style -> style.fixed(MODAL_WIDTH, MODAL_HEIGHT));
        window.arrange(new MutableRect(modalX, modalY, MODAL_WIDTH, MODAL_HEIGHT));
    }

    private void buildWindow() {
        ShopStyles.surface(window, ShopTheme.BG_MODAL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
        window.layout(style -> style.fixed(MODAL_WIDTH, MODAL_HEIGHT)
                .padding(12.0f)
                .gap(8.0f)
                .justifyContent(Justify.SPACE_BETWEEN)
                .flexNone());

        Label title = new Label(I18n.get("shop.ui.scale.title"));
        title.color().setArgb(ShopTheme.TEXT_GOLD);
        window.addChild(title);

        hintLabel.color().setArgb(ShopTheme.TEXT_MUTED);
        window.addChild(hintLabel);

        // Ряд: [-] ползунок [+] значение
        HBox sliderRow = new HBox();
        sliderRow.layout(style -> style.widthPercent(100.0f).alignItems(Align.CENTER).gap(6.0f).flexNone());

        Button minus = smallButton("-");
        minus.onClick(event -> apply(ShopUiScale.get() - ShopUiScale.STEP));

        slider.range(ShopUiScale.MIN, ShopUiScale.MAX).step(ShopUiScale.STEP).value(ShopUiScale.get());
        slider.trackColor().setArgb(ShopTheme.BG_INPUT);
        slider.fillColor().setArgb(ShopTheme.GOLD_MUTED);
        slider.knobColor().setArgb(ShopTheme.GOLD_PRIMARY);
        slider.layout(style -> style.height(14.0f).flexGrow(1.0f));
        slider.onValueChanged(event -> {
            showValue(event.newValue());
            if (!slider.dragging()) apply(event.newValue());
        });

        Button plus = smallButton("+");
        plus.onClick(event -> apply(ShopUiScale.get() + ShopUiScale.STEP));

        valueLabel.color().setArgb(ShopTheme.TEXT_PRIMARY);
        valueLabel.layout(style -> style.minWidth(34.0f).flexNone());

        sliderRow.addChild(minus);
        sliderRow.addChild(slider);
        sliderRow.addChild(plus);
        sliderRow.addChild(valueLabel);
        window.addChild(sliderRow);

        // Экран из UI-пака вместо встроенного
        Checkbox customUi = new Checkbox(I18n.get("shop.ui.custom_ui.toggle"));
        ShopPropertyRows.styleCheckbox(customUi);
        customUi.checked(ShopUiScreen.enabled());
        customUi.layout(style -> style.height(14.0f).flexNone());
        customUi.onStateChanged(event -> ShopUiScreen.setEnabled(customUi.checked()));
        window.addChild(customUi);

        Label customUiHint = new Label(I18n.get(ShopUiScreen.available()
                ? "shop.ui.custom_ui.hint" : "shop.ui.custom_ui.missing"));
        customUiHint.color().setArgb(ShopTheme.TEXT_MUTED);
        window.addChild(customUiHint);

        // Кнопки
        HBox buttons = new HBox();
        buttons.layout(style -> style.widthPercent(100.0f).justifyContent(Justify.END).gap(6.0f).flexNone());

        Button reset = new Button(I18n.get("shop.ui.scale.reset"));
        ShopStyles.button(reset);
        reset.textColor().setArgb(ShopTheme.TEXT_SECONDARY);
        reset.textPadding(8.0f, 1.0f);
        reset.layout(style -> style.height(22.0f).flexNone());
        reset.onClick(event -> apply(ShopUiScale.DEFAULT));

        Button done = new Button(I18n.get("shop.ui.scale.done"));
        ShopStyles.surface(done, ShopTheme.BUY_BG, ShopTheme.GOLD_SOFT_BORDER, ShopTheme.RADIUS_BUTTON);
        done.hoverBackground().setArgb(ShopTheme.BUY_BG_HOVER);
        done.pressedBackground().setArgb(ShopTheme.BUY_BG_PRESSED);
        done.textColor().setArgb(ShopTheme.TEXT_ON_GOLD);
        done.focusRingVisible(false);
        done.textPadding(10.0f, 1.0f);
        done.layout(style -> style.height(22.0f).flexNone());
        done.onClick(event -> closeSelf());

        buttons.addChild(reset);
        buttons.addChild(done);
        window.addChild(buttons);

        addChild(window);
    }

    private static Button smallButton(String text) {
        Button button = new Button(text);
        ShopStyles.button(button);
        button.textPadding(0.0f, 0.0f);
        button.layout(style -> style.fixed(20.0f, 20.0f).flexNone());
        return button;
    }

    private void apply(float value) {
        ShopUiScale.set(value);
        slider.value(ShopUiScale.get());
        showValue(ShopUiScale.get());
    }

    /** Подпись значения и итогового масштаба: «GUI Scale 5 × 80% = 4». */
    private void showValue(float value) {
        valueLabel.text(ShopUiScale.percent(value));
        double gui = ShopUiScale.minecraftGuiScale();
        double effective = gui * Math.round(value / ShopUiScale.STEP) * ShopUiScale.STEP;
        hintLabel.text(I18n.get("shop.ui.scale.hint", format(gui), ShopUiScale.percent(value), format(effective)));
    }

    private static String format(double value) {
        return Math.abs(value - Math.rint(value)) < 0.001
                ? String.valueOf((long) Math.rint(value))
                : String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    }

    private void closeSelf() {
        if (parent() instanceof OverlayLayer layer) {
            layer.removeOverlay(this);
        } else {
            ShopScreenController.closeModal(this);
        }
    }

    /** Ползунок, который применяет масштаб, когда перетаскивание закончилось. */
    private final class ScaleSlider extends Slider {

        @Override
        public void handle(Event event) {
            boolean wasDragging = dragging();
            super.handle(event);
            if (wasDragging && !dragging()) {
                apply(value());
            }
        }
    }
}
