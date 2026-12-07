package dev.sixik.sdmshop2.libs.shop.scripting.api;

/**
 * Кто зарегистрировал скриптовый обработчик. От источника зависит, когда обработчик снимается:
 * <ul>
 *     <li>{@link #KUBEJS} — при каждой перезагрузке данных ({@code /reload}): KubeJS заново выполняет
 *     серверные скрипты и регистрирует обработчики в событии {@code SDMShop.register};</li>
 *     <li>{@link #CRAFTTWEAKER} — через undo-действия CraftTweaker перед повторным запуском скриптов;</li>
 *     <li>{@link #JAVA} — никогда автоматически: мод сам решает, когда вызвать {@link ScriptRegistration#remove()}.</li>
 * </ul>
 */
public enum ScriptSource {
    JAVA,
    KUBEJS,
    CRAFTTWEAKER
}
