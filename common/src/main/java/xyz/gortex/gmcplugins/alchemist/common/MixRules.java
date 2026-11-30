// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Неизменяемый набор правил смешивания и чистая функция {@link #mix}. */
public final class MixRules {
    private final Set<PotionForm> forms;
    private final boolean allowRemix;
    private final Set<EffectKey> blocked;
    private final List<List<EffectKey>> incompatible;
    private final MergeProfile profile;
    private final MixLimits limits;

    private MixRules(Builder builder) {
        if (builder.forms.isEmpty()) {
            throw new IllegalArgumentException("at least one potion form must be allowed");
        }
        this.forms = Collections.unmodifiableSet(EnumSet.copyOf(builder.forms));
        this.allowRemix = builder.allowRemix;
        this.blocked = Collections.unmodifiableSet(new HashSet<>(builder.blocked));
        this.incompatible = Collections.unmodifiableList(new ArrayList<>(builder.incompatible));
        this.profile = builder.profile;
        this.limits = builder.limits;
    }

    /** Значения сгенерированного конфига (Р9, Р11). */
    public static MixRules cautiousDefaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public Set<PotionForm> forms() {
        return forms;
    }

    public boolean allowRemix() {
        return allowRemix;
    }

    public Set<EffectKey> blocked() {
        return blocked;
    }

    public List<List<EffectKey>> incompatible() {
        return incompatible;
    }

    public MergeProfile profile() {
        return profile;
    }

    public MixLimits limits() {
        return limits;
    }

    /**
     * Проверяет, можно ли смешивать зелье само по себе: форма, повтор смеси, запреты, наличие эффектов.
     * Нужна меню, чтобы сразу показать неподходящие зелья.
     *
     * @return отказ или пусто, если зелье можно выбрать
     */
    public Optional<MixOutcome> checkInput(PotionSnapshot potion) {
        if (!forms.contains(potion.form())) {
            return reject(RejectReason.FORM_NOT_ALLOWED);
        }
        if (potion.mixed() && !allowRemix) {
            return reject(RejectReason.ALREADY_MIXED);
        }
        if (potion.effects().isEmpty()) {
            return reject(RejectReason.NO_EFFECTS);
        }
        List<EffectKey> found = new ArrayList<>();
        for (EffectInstance effect : potion.effects()) {
            if (blocked.contains(effect.key())) {
                found.add(effect.key());
            }
        }
        if (!found.isEmpty()) {
            return Optional.of(MixOutcome.rejected(RejectReason.BLOCKED_EFFECT, found));
        }
        return Optional.empty();
    }

    private static Optional<MixOutcome> reject(RejectReason reason) {
        return Optional.of(MixOutcome.rejected(reason, Collections.<EffectKey>emptyList()));
    }

    /** Смешивает два зелья. Порядок эффектов: эффекты первого, затем новые эффекты второго. */
    public MixOutcome mix(PotionSnapshot first, PotionSnapshot second) {
        Optional<MixOutcome> firstCheck = checkInput(first);
        if (firstCheck.isPresent()) {
            return firstCheck.get();
        }
        Optional<MixOutcome> secondCheck = checkInput(second);
        if (secondCheck.isPresent()) {
            return secondCheck.get();
        }
        if (first.form() != second.form()) {
            return MixOutcome.rejected(RejectReason.FORM_MISMATCH, Collections.<EffectKey>emptyList());
        }
        Map<EffectKey, EffectInstance> merged = new LinkedHashMap<>();
        for (EffectInstance effect : first.effects()) {
            merged.put(effect.key(), effect);
        }
        for (EffectInstance effect : second.effects()) {
            EffectInstance current = merged.get(effect.key());
            merged.put(effect.key(), current == null ? effect : profile.merge(current, effect));
        }
        for (List<EffectKey> pair : incompatible) {
            if (merged.containsKey(pair.get(0)) && merged.containsKey(pair.get(1))) {
                return MixOutcome.rejected(RejectReason.INCOMPATIBLE_EFFECTS, pair);
            }
        }
        if (merged.size() > limits.maxEffects()) {
            return MixOutcome.rejected(RejectReason.TOO_MANY_EFFECTS, Collections.<EffectKey>emptyList());
        }
        List<EffectInstance> effects = new ArrayList<>(merged.size());
        for (EffectInstance effect : merged.values()) {
            effects.add(limits.clamp(effect));
        }
        Integer color = Colors.blend(first.color(), second.color());
        return MixOutcome.mixed(PotionSnapshot.of(first.form(), effects, color, true));
    }

    /** Построитель с «осторожными» значениями по умолчанию. */
    public static final class Builder {
        private final Set<PotionForm> forms = EnumSet.allOf(PotionForm.class);
        private boolean allowRemix;
        private final Set<EffectKey> blocked = new HashSet<>(Arrays.asList(
                EffectKey.minecraft("instant_damage"), EffectKey.minecraft("poison")));
        private final List<List<EffectKey>> incompatible = new ArrayList<>();
        private MergeProfile profile = MergeProfile.MAX;
        private MixLimits limits = MixLimits.CAUTIOUS;

        private Builder() {
        }

        public Builder forms(Collection<PotionForm> value) {
            forms.clear();
            forms.addAll(value);
            return this;
        }

        public Builder allowRemix(boolean value) {
            allowRemix = value;
            return this;
        }

        public Builder blocked(Collection<EffectKey> value) {
            blocked.clear();
            blocked.addAll(value);
            return this;
        }

        /**
         * @throws IllegalArgumentException если эффект указан в паре сам с собой
         */
        public Builder incompatible(EffectKey a, EffectKey b) {
            Objects.requireNonNull(a, "a");
            Objects.requireNonNull(b, "b");
            if (a.equals(b)) {
                throw new IllegalArgumentException("effect cannot be incompatible with itself: " + a);
            }
            incompatible.add(Collections.unmodifiableList(Arrays.asList(a, b)));
            return this;
        }

        public Builder profile(MergeProfile value) {
            profile = Objects.requireNonNull(value, "profile");
            return this;
        }

        public Builder limits(MixLimits value) {
            limits = Objects.requireNonNull(value, "limits");
            return this;
        }

        public MixRules build() {
            return new MixRules(this);
        }
    }
}
