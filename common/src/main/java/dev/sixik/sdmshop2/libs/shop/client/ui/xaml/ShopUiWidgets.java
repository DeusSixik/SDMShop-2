package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.xaml.XamlProperty;
import dev.sixik.unigui.xaml.XamlWidget;
import dev.sixik.unigui.xaml.schema.SchemaContributions;

/**
 * Виджеты магазина, доступные в разметке паков.
 */
public final class ShopUiWidgets {
    private static boolean registered;

    private ShopUiWidgets() {
    }

    /**
     * Добавляет виджеты в схему XAML; повторный вызов ничего не делает.
     */
    public static synchronized void register() {
        if (registered) return;
        SchemaContributions.registerAnnotated(Icon.class);
        SchemaContributions.registerAnnotated(Visual.class);
        registered = true;
    }

    /**
     * Иконка по ключу {@link ShopUiIcons}: предмет, текстура, символ, иконка товара, категории или валюты.
     *
     * <pre>{@code <SdmShopIcon icon="{Param Icon}" size="16"/>}</pre>
     */
    @XamlWidget("SdmShopIcon")
    public static class Icon extends Box {
        private String key = "";
        private float size = 16.0f;

        public Icon() {
            themeEnabled(false);
            layout(style -> style.fixed(size, size).flexNone().alignItems(Align.CENTER).justifyContent(Justify.CENTER));
        }

        /**
         * @param value ключ иконки
         * @return этот виджет
         */
        @XamlProperty(value = "icon", category = "SDM Shop", defaultValue = "",
                description = "Icon key: item:<id>, texture:<path>, text:<symbol> or a key from SDM Shop data.")
        public Icon icon(String value) {
            String next = value == null ? "" : value;
            if (!next.equals(key)) {
                key = next;
                rebuild();
            }
            return this;
        }

        /**
         * @return ключ иконки
         */
        public String icon() {
            return key;
        }

        /**
         * @param value сторона иконки в единицах UI
         * @return этот виджет
         */
        @XamlProperty(value = "size", category = "SDM Shop", defaultValue = "16", description = "Icon side.")
        public Icon size(float value) {
            float next = Float.isFinite(value) && value > 0 ? value : 16.0f;
            if (next != size) {
                size = next;
                layout(style -> style.fixed(size, size));
                rebuild();
            }
            return this;
        }

        private void rebuild() {
            clearChildren();
            Widget child = ShopUiIcons.icon(key, size);
            if (child != null) addChild(child);
        }
    }

    /**
     * Компонент товара его собственным виджетом, как во встроенном каталоге. Подходит для наград и цен аддонов,
     * у которых нет данных для разметки.
     *
     * <pre>{@code <SdmShopVisual component="{Param Visual}"/>}</pre>
     */
    @XamlWidget("SdmShopVisual")
    public static class Visual extends Box {
        private String key = "";

        public Visual() {
            themeEnabled(false);
        }

        /**
         * @param value ключ компонента {@code sdm:component/...}
         * @return этот виджет
         */
        @XamlProperty(value = "component", category = "SDM Shop", defaultValue = "",
                description = "Component key from SDM Shop data (Reward.visual, Cost.visual).")
        public Visual component(String value) {
            String next = value == null ? "" : value;
            if (!next.equals(key)) {
                key = next;
                clearChildren();
                Widget child = ShopUiIcons.visual(key);
                if (child != null) addChild(child);
            }
            return this;
        }

        /**
         * @return ключ компонента
         */
        public String component() {
            return key;
        }
    }
}
