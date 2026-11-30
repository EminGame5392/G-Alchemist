// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.Locale;

/** Форма зелья. Ключ конфига совпадает с material ID Minecraft. */
public enum PotionForm {
    POTION("potion"),
    SPLASH("splash_potion"),
    LINGERING("lingering_potion");

    private final String configKey;

    PotionForm(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }

    public String materialId() {
        return "minecraft:" + configKey;
    }

    /**
     * Длительность, которую эффект получает от предмета этой формы, по длительности «как при питье».
     * Облако lingering накладывает четверть, как у ванильного lingering-зелья; мгновенные эффекты
     * не меняются. Внутри G-Alchemist пределы и слияние считаются по длительности питья.
     */
    public int appliedTicks(EffectKey key, int drinkTicks) {
        if (this != LINGERING || EffectInstance.isInstant(key)) {
            return drinkTicks;
        }
        return Math.max(1, drinkTicks / 4);
    }

    /** Обратное к {@link #appliedTicks}: длительность питья по длительности, записанной в предмет. */
    public int drinkTicks(EffectKey key, int appliedTicks) {
        if (this != LINGERING || EffectInstance.isInstant(key)) {
            return appliedTicks;
        }
        return (int) Math.min(Integer.MAX_VALUE, appliedTicks * 4L);
    }

    /**
     * @throws IllegalArgumentException для неизвестной формы
     */
    public static PotionForm fromConfigKey(String raw) {
        String key = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (key.startsWith("minecraft:")) {
            key = key.substring("minecraft:".length());
        }
        for (PotionForm form : values()) {
            if (form.configKey.equals(key)) {
                return form;
            }
        }
        throw new IllegalArgumentException("unknown potion form: " + raw);
    }
}
