// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.Function;

/**
 * Файлы по умолчанию в каталоге данных G-Core: {@code configs/galchemist/settings.yml} и
 * {@code locales/galchemist/ru_RU.yml}. Существующий файл оператора не перезаписывается.
 * Выполняется один раз при включении плагина, до начала игровых тиков.
 */
public final class DefaultFiles {
    static final String SETTINGS = "galchemist/settings.yml";
    static final String LOCALE = "galchemist/ru_RU.yml";

    private final Path coreDataFolder;
    private final Function<String, InputStream> resources;

    /**
     * @param coreDataFolder {@code plugins/G-Core}
     * @param resources      открывает ресурс JAR по пути или возвращает {@code null}
     */
    public DefaultFiles(Path coreDataFolder, Function<String, InputStream> resources) {
        this.coreDataFolder = coreDataFolder;
        this.resources = resources;
    }

    public Path settingsFile() {
        return coreDataFolder.resolve("configs").resolve(SETTINGS);
    }

    public Path localeFile() {
        return coreDataFolder.resolve("locales").resolve(LOCALE);
    }

    /** @return {@code true}, если хотя бы один файл создан */
    public boolean install() throws IOException {
        boolean settings = copyIfAbsent(SETTINGS, settingsFile());
        boolean locale = copyIfAbsent(LOCALE, localeFile());
        boolean menu = copyIfAbsent("galchemist/menu.yml", coreDataFolder.resolve("configs/galchemist/menu.yml"));
        return settings || locale || menu;
    }

    private boolean copyIfAbsent(String resource, Path target) throws IOException {
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        Files.createDirectories(target.getParent());
        try (InputStream input = resources.apply(resource)) {
            if (input == null) {
                throw new IOException("bundled resource is missing: " + resource);
            }
            Files.copy(input, target);
            return true;
        } catch (FileAlreadyExistsException concurrent) {
            return false;
        }
    }
}
