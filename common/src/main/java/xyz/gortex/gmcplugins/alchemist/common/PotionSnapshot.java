// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Неизменяемый снимок зелья для правил смешивания: форма, итоговые эффекты, цвет и маркер смеси.
 * Повторяющиеся эффекты одного зелья сводятся к одному: побеждает более высокий уровень, затем
 * более длинная длительность. Так игрок получает эффект и при питье.
 */
public final class PotionSnapshot {
    private final PotionForm form;
    private final List<EffectInstance> effects;
    private final Integer color;
    private final boolean mixed;

    private PotionSnapshot(PotionForm form, List<EffectInstance> effects, Integer color, boolean mixed) {
        this.form = Objects.requireNonNull(form, "form");
        this.effects = Collections.unmodifiableList(collapse(Objects.requireNonNull(effects, "effects")));
        if (color != null && (color < 0 || color > 0xFFFFFF)) {
            throw new IllegalArgumentException("color must be 0xRRGGBB: " + color);
        }
        this.color = color;
        this.mixed = mixed;
    }

    /**
     * @param color цвет 0xRRGGBB или {@code null}, если у зелья нет собственного цвета
     */
    public static PotionSnapshot of(PotionForm form, List<EffectInstance> effects, Integer color, boolean mixed) {
        return new PotionSnapshot(form, effects, color, mixed);
    }

    private static List<EffectInstance> collapse(List<EffectInstance> source) {
        Map<EffectKey, EffectInstance> byKey = new LinkedHashMap<>();
        for (EffectInstance effect : source) {
            Objects.requireNonNull(effect, "effect");
            EffectInstance current = byKey.get(effect.key());
            if (current == null || stronger(effect, current)) {
                byKey.put(effect.key(), effect);
            }
        }
        return new ArrayList<>(byKey.values());
    }

    private static boolean stronger(EffectInstance candidate, EffectInstance current) {
        if (candidate.amplifier() != current.amplifier()) {
            return candidate.amplifier() > current.amplifier();
        }
        return candidate.durationTicks() > current.durationTicks();
    }

    public PotionForm form() {
        return form;
    }

    public List<EffectInstance> effects() {
        return effects;
    }

    public OptionalInt color() {
        return color == null ? OptionalInt.empty() : OptionalInt.of(color);
    }

    public boolean mixed() {
        return mixed;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof PotionSnapshot)) {
            return false;
        }
        PotionSnapshot that = (PotionSnapshot) other;
        return form == that.form && effects.equals(that.effects) && Objects.equals(color, that.color)
                && mixed == that.mixed;
    }

    @Override
    public int hashCode() {
        return Objects.hash(form, effects, color, mixed);
    }

    @Override
    public String toString() {
        return form + effects.toString() + (mixed ? "*" : "");
    }
}
