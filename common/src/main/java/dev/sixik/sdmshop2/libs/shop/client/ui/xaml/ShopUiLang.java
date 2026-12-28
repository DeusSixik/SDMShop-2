package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.unigui.xaml.UiValue;
import dev.sixik.unigui.xaml.load.MarkupExtension;
import dev.sixik.unigui.xaml.load.MarkupExtensionRegistry;
import dev.sixik.unigui.xaml.logic.GraphComments;
import net.minecraft.client.resources.language.I18n;

/**
 * Перевод надписей в разметке паков: {@code text="{Lang shop.ui.offer_element.button.buy}"} берёт строку из языковых файлов
 * Minecraft (assets/&lt;мод&gt;/lang), поэтому пак игрока может использовать и свои ключи из ресурс-пака.
 *
 * <p>Текст подставляется при загрузке экрана; смена языка видна при следующем открытии. Для текста из графа есть нода
 * {@code SdmShop.Translate}. Комментарии графов ({@code <Comment Text="ключ"/>}) редактор UniGUI показывает
 * переведёнными, а в файле остаётся ключ.</p>
 */
public final class ShopUiLang {
    /**
     * Имя расширения в разметке.
     */
    public static final String NAME = "Lang";

    static final MarkupExtension EXTENSION = (context, use, target) -> {
        UiValue key = use.argument("Key", 0);
        if (!(key instanceof UiValue.Literal literal) || literal.text().isBlank()) {
            throw new IllegalArgumentException("Lang requires a translation key, for example {Lang shop.ui.offer_element.button.buy}");
        }
        target.setText(translate(literal.text().trim()));
    };

    private static boolean registered;

    private ShopUiLang() {
    }

    /**
     * Добавляет {@code {Lang}} в общий набор расширений UniGUI и включает перевод комментариев графов в редакторе;
     * повторный вызов ничего не делает. Если другое дополнение уже зарегистрировало {@code Lang}, остаётся его
     * реализация.
     */
    public static synchronized void register() {
        if (registered) return;
        try {
            MarkupExtensionRegistry.DEFAULT.register(NAME, EXTENSION);
        } catch (IllegalArgumentException taken) {
            // уже есть
        }
        // Текст без перевода I18n возвращает как есть, поэтому обычные комментарии не меняются.
        GraphComments.translator(text -> translate(text));
        registered = true;
    }

    /**
     * @param key  ключ перевода
     * @param args аргументы {@code %s}
     * @return перевод или сам ключ, если перевода нет
     */
    public static String translate(String key, Object... args) {
        try {
            return I18n.get(key, args);
        } catch (RuntimeException | LinkageError headless) {
            return key;
        }
    }
}
