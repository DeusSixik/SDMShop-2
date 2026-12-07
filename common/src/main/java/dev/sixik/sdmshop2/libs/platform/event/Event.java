package dev.sixik.sdmshop2.libs.platform.event;

/**
 * Событие со слушателями-функциональными интерфейсами и «вызывателем» того же типа.
 * <p>
 * Локальная замена {@code dev.architectury.event.Event}: в SDM-Advanced-Library есть только
 * {@code EventBus} с record-событиями без возвращаемого значения, а публичные события магазина
 * (в том числе используемые скриптами KubeJS/CraftTweaker) возвращают результат и прерывают цепочку.
 *
 * @param <T> тип слушателя
 */
public interface Event<T> {

    /**
     * @return объект, вызывающий всех зарегистрированных слушателей по правилам события
     */
    T invoker();

    void register(T listener);

    void unregister(T listener);

    boolean isRegistered(T listener);

    void clearListeners();

    /**
     * @return {@code true}, если зарегистрирован хотя бы один слушатель
     */
    boolean hasListeners();
}
