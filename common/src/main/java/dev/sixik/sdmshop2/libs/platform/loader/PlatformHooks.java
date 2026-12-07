package dev.sixik.sdmshop2.libs.platform.loader;

import java.nio.file.Path;
import java.util.ServiceLoader;

/**
 * Сведения о текущем лоадере, которых нет в SDM-Advanced-Library.
 * <p>
 * Реализация находится в модуле каждого лоадера (fabric/forge/neoforge) и подключается через
 * {@link ServiceLoader} ({@code META-INF/services/dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks}).
 * Заменяет {@code dev.architectury.platform.Platform}.
 */
public interface PlatformHooks {

    /**
     * @return папка конфигурации игры/сервера ({@code config/})
     */
    Path configDir();

    /**
     * @param modId идентификатор мода
     * @return {@code true}, если мод загружен
     */
    boolean isModLoaded(String modId);

    /**
     * @return {@code true} на физическом клиенте (в том числе в одиночной игре)
     */
    boolean isPhysicalClient();

    /**
     * @return {@code true} при запуске из среды разработки
     */
    boolean isDevelopmentEnvironment();

    /**
     * @return реализация текущего лоадера; при отсутствии (например, в юнит-тестах) — {@link Fallback}
     */
    static PlatformHooks get() {
        return Holder.INSTANCE;
    }

    /**
     * Ленивая загрузка реализации.
     */
    final class Holder {
        private static final PlatformHooks INSTANCE = ServiceLoader.load(PlatformHooks.class, PlatformHooks.class.getClassLoader())
                .findFirst()
                .orElseGet(Fallback::new);

        private Holder() {
        }
    }

    /**
     * Реализация по умолчанию для окружения без лоадера (юнит-тесты): рабочая папка, сервер, не dev.
     */
    final class Fallback implements PlatformHooks {
        @Override
        public Path configDir() {
            return Path.of("config").toAbsolutePath();
        }

        @Override
        public boolean isModLoaded(String modId) {
            return false;
        }

        @Override
        public boolean isPhysicalClient() {
            return false;
        }

        @Override
        public boolean isDevelopmentEnvironment() {
            return false;
        }
    }
}
