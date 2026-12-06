package dev.sixik.sdmshop2.libs.platform.event;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Создание {@link Event}. Повторяет используемую модом часть {@code dev.architectury.event.EventFactory}.
 */
public final class EventFactory {

    private EventFactory() {
    }

    /**
     * @param invokerFactory строит вызыватель по актуальному (неизменяемому снимку) списку слушателей
     */
    public static <T> Event<T> of(Function<List<T>, T> invokerFactory) {
        return new SimpleEvent<>(invokerFactory);
    }

    /**
     * Событие, вызывающее всех слушателей по очереди; результат вызова — {@code null}/значение по умолчанию.
     *
     * @param type интерфейс слушателя
     */
    @SuppressWarnings("unchecked")
    public static <T> Event<T> createLoop(Class<T> type) {
        Objects.requireNonNull(type, "type");
        return of(listeners -> (T) Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, loop(listeners)));
    }

    /**
     * Вариант {@link #createLoop(Class)}, выводящий тип слушателя из пустого массива.
     */
    @SafeVarargs
    @SuppressWarnings("unchecked")
    public static <T> Event<T> createLoop(T... typeGetter) {
        if (typeGetter.length != 0) throw new IllegalArgumentException("Pass no arguments");
        return createLoop((Class<T>) typeGetter.getClass().getComponentType());
    }

    private static <T> InvocationHandler loop(List<T> listeners) {
        return (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return objectMethod(proxy, method, args);
            }
            for (T listener : listeners) {
                try {
                    method.invoke(listener, args);
                } catch (InvocationTargetException exception) {
                    throw exception.getCause();
                }
            }
            return defaultValue(method.getReturnType());
        };
    }

    private static Object objectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> "EventInvoker@" + Integer.toHexString(System.identityHashCode(proxy));
        };
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == long.class) return 0L;
        if (type == float.class) return 0F;
        if (type == double.class) return 0D;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        return 0;
    }

    private static final class SimpleEvent<T> implements Event<T> {
        private final Function<List<T>, T> invokerFactory;
        private final List<T> listeners = new CopyOnWriteArrayList<>();
        private volatile T invoker;

        private SimpleEvent(Function<List<T>, T> invokerFactory) {
            this.invokerFactory = Objects.requireNonNull(invokerFactory, "invokerFactory");
        }

        @Override
        public T invoker() {
            T current = invoker;
            if (current == null) {
                synchronized (this) {
                    current = invoker;
                    if (current == null) {
                        current = invokerFactory.apply(Collections.unmodifiableList(List.copyOf(listeners)));
                        invoker = current;
                    }
                }
            }
            return current;
        }

        @Override
        public synchronized void register(T listener) {
            listeners.add(Objects.requireNonNull(listener, "listener"));
            invoker = null;
        }

        @Override
        public synchronized void unregister(T listener) {
            listeners.remove(listener);
            invoker = null;
        }

        @Override
        public boolean isRegistered(T listener) {
            return listeners.contains(listener);
        }

        @Override
        public synchronized void clearListeners() {
            listeners.clear();
            invoker = null;
        }

        @Override
        public boolean hasListeners() {
            return !listeners.isEmpty();
        }
    }
}
