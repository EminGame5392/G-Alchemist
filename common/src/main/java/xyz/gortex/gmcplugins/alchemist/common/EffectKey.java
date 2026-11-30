// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.regex.Pattern;

/**
 * Namespaced идентификатор эффекта, например {@code minecraft:instant_damage}.
 * Сравнение идёт по ключу, а не по устаревшим именам Bukkit вроде {@code HARM}.
 */
public final class EffectKey implements Comparable<EffectKey> {
    private static final Pattern FORMAT = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private final String value;

    private EffectKey(String value) {
        this.value = value;
    }

    /**
     * Разбирает ключ. Значение без namespace получает {@code minecraft:}.
     *
     * @throws IllegalArgumentException если ключ пустой или содержит недопустимые символы
     */
    public static EffectKey of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("effect key is null");
        }
        String value = raw.trim();
        if (value.indexOf(':') < 0) {
            value = "minecraft:" + value;
        }
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid effect key: " + raw);
        }
        return new EffectKey(value);
    }

    public static EffectKey minecraft(String path) {
        return of("minecraft:" + path);
    }

    public String value() {
        return value;
    }

    public String namespace() {
        return value.substring(0, value.indexOf(':'));
    }

    public String path() {
        return value.substring(value.indexOf(':') + 1);
    }

    @Override
    public int compareTo(EffectKey other) {
        return value.compareTo(other.value);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof EffectKey && ((EffectKey) other).value.equals(value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
