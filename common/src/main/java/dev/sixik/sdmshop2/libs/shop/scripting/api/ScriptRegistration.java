package dev.sixik.sdmshop2.libs.shop.scripting.api;

/**
 * Регистрация скриптового обработчика в {@link ShopScripts}. Повторный вызов {@link #remove()} безопасен.
 */
@FunctionalInterface
public interface ScriptRegistration {

    /** Пустая регистрация (например, для отклонённого обработчика {@code null}). */
    ScriptRegistration NONE = () -> {};

    /** Снимает обработчик. */
    void remove();
}
