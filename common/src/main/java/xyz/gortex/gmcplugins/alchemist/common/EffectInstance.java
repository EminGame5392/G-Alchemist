// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Неизменяемый эффект зелья: уровень считается с нуля, длительность — в тиках. */
public final class EffectInstance {
    private static final Set<EffectKey> INSTANT = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            EffectKey.minecraft("instant_health"),
            EffectKey.minecraft("instant_damage"),
            EffectKey.minecraft("saturation"))));

    private final EffectKey key;
    private final int amplifier;
    private final int durationTicks;
    private final boolean ambient;
    private final boolean particles;
    private final boolean icon;

    private EffectInstance(EffectKey key, int amplifier, int durationTicks,
                           boolean ambient, boolean particles, boolean icon) {
        this.key = Objects.requireNonNull(key, "key");
        if (amplifier < 0 || amplifier > 255) {
            throw new IllegalArgumentException("amplifier out of range: " + amplifier);
        }
        if (durationTicks < 1) {
            throw new IllegalArgumentException("duration must be positive: " + durationTicks);
        }
        this.amplifier = amplifier;
        this.durationTicks = isInstant(key) ? 1 : durationTicks;
        this.ambient = ambient;
        this.particles = particles;
        this.icon = icon;
    }

    public static EffectInstance of(EffectKey key, int amplifier, int durationTicks,
                                    boolean ambient, boolean particles, boolean icon) {
        return new EffectInstance(key, amplifier, durationTicks, ambient, particles, icon);
    }

    /** Эффект с флагами обычного ванильного зелья. */
    public static EffectInstance vanilla(EffectKey key, int amplifier, int durationTicks) {
        return new EffectInstance(key, amplifier, durationTicks, false, true, true);
    }

    /** Мгновенные эффекты не имеют длительности; она всегда равна одному тику. */
    public static boolean isInstant(EffectKey key) {
        return INSTANT.contains(key);
    }

    public EffectKey key() {
        return key;
    }

    public int amplifier() {
        return amplifier;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public boolean ambient() {
        return ambient;
    }

    public boolean particles() {
        return particles;
    }

    public boolean icon() {
        return icon;
    }

    public boolean instant() {
        return isInstant(key);
    }

    public EffectInstance withAmplifier(int value) {
        return new EffectInstance(key, value, durationTicks, ambient, particles, icon);
    }

    public EffectInstance withDuration(int ticks) {
        return new EffectInstance(key, amplifier, ticks, ambient, particles, icon);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EffectInstance)) {
            return false;
        }
        EffectInstance that = (EffectInstance) other;
        return key.equals(that.key) && amplifier == that.amplifier && durationTicks == that.durationTicks
                && ambient == that.ambient && particles == that.particles && icon == that.icon;
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, amplifier, durationTicks, ambient, particles, icon);
    }

    @Override
    public String toString() {
        return key + "[" + amplifier + "," + durationTicks + "t]";
    }
}
