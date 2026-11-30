// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

/**
 * Пределы результата. Уровень и длительность урезаются до предела, превышение числа эффектов
 * даёт отказ (решение П1).
 */
public final class MixLimits {
    /** «Осторожные» значения по умолчанию (Р9): уровень II, 8 минут, 6 эффектов. */
    public static final MixLimits CAUTIOUS = new MixLimits(1, 8 * 60 * 20, 6);

    private final int maxAmplifier;
    private final int maxDurationTicks;
    private final int maxEffects;

    private MixLimits(int maxAmplifier, int maxDurationTicks, int maxEffects) {
        if (maxAmplifier < 0 || maxAmplifier > 255) {
            throw new IllegalArgumentException("max amplifier must be 0..255: " + maxAmplifier);
        }
        if (maxDurationTicks < 1) {
            throw new IllegalArgumentException("max duration must be positive: " + maxDurationTicks);
        }
        if (maxEffects < 1) {
            throw new IllegalArgumentException("max effects must be positive: " + maxEffects);
        }
        this.maxAmplifier = maxAmplifier;
        this.maxDurationTicks = maxDurationTicks;
        this.maxEffects = maxEffects;
    }

    public static MixLimits of(int maxAmplifier, int maxDurationTicks, int maxEffects) {
        return new MixLimits(maxAmplifier, maxDurationTicks, maxEffects);
    }

    public int maxAmplifier() {
        return maxAmplifier;
    }

    public int maxDurationTicks() {
        return maxDurationTicks;
    }

    public int maxEffects() {
        return maxEffects;
    }

    EffectInstance clamp(EffectInstance effect) {
        EffectInstance result = effect;
        if (result.amplifier() > maxAmplifier) {
            result = result.withAmplifier(maxAmplifier);
        }
        if (result.durationTicks() > maxDurationTicks) {
            result = result.withDuration(maxDurationTicks);
        }
        return result;
    }
}
