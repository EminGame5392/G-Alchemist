// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.Locale;

/** Правило объединения двух одинаковых эффектов. Выбирается ключом {@code merge-profile}. */
public enum MergeProfile {
    /** Правило SeeAlchemist: длительности складываются, равные уровни дают +1, иначе максимум. */
    CLASSIC("classic") {
        @Override
        int amplifier(EffectInstance a, EffectInstance b) {
            return a.amplifier() == b.amplifier() ? a.amplifier() + 1 : Math.max(a.amplifier(), b.amplifier());
        }

        @Override
        long duration(EffectInstance a, EffectInstance b) {
            return (long) a.durationTicks() + b.durationTicks();
        }
    },
    /** Максимум уровня и длительности, без усиления. */
    MAX("max") {
        @Override
        int amplifier(EffectInstance a, EffectInstance b) {
            return Math.max(a.amplifier(), b.amplifier());
        }

        @Override
        long duration(EffectInstance a, EffectInstance b) {
            return Math.max(a.durationTicks(), b.durationTicks());
        }
    },
    /** Длительности складываются, уровень — максимум. */
    SUM_DURATION("sum-duration") {
        @Override
        int amplifier(EffectInstance a, EffectInstance b) {
            return Math.max(a.amplifier(), b.amplifier());
        }

        @Override
        long duration(EffectInstance a, EffectInstance b) {
            return (long) a.durationTicks() + b.durationTicks();
        }
    };

    private final String configKey;

    MergeProfile(String configKey) {
        this.configKey = configKey;
    }

    abstract int amplifier(EffectInstance a, EffectInstance b);

    abstract long duration(EffectInstance a, EffectInstance b);

    public String configKey() {
        return configKey;
    }

    /**
     * Объединяет два эффекта одного ключа. Результат ещё не ограничен пределами {@link MixLimits}.
     * Уровень не выходит за 255, длительность — за {@link Integer#MAX_VALUE}.
     */
    public EffectInstance merge(EffectInstance a, EffectInstance b) {
        if (!a.key().equals(b.key())) {
            throw new IllegalArgumentException("different effects: " + a.key() + ", " + b.key());
        }
        int amplifier = Math.min(255, amplifier(a, b));
        int duration = (int) Math.min(Integer.MAX_VALUE, duration(a, b));
        return EffectInstance.of(a.key(), amplifier, duration,
                a.ambient() && b.ambient(), a.particles() || b.particles(), a.icon() || b.icon());
    }

    /**
     * @throws IllegalArgumentException для неизвестного профиля
     */
    public static MergeProfile fromConfigKey(String raw) {
        String key = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        for (MergeProfile profile : values()) {
            if (profile.configKey.equals(key)) {
                return profile;
            }
        }
        throw new IllegalArgumentException("unknown merge profile: " + raw);
    }
}
