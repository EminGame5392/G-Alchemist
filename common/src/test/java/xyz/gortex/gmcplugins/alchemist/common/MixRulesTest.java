// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class MixRulesTest {
    private static final EffectKey SPEED = EffectKey.minecraft("speed");
    private static final EffectKey SLOWNESS = EffectKey.minecraft("slowness");
    private static final EffectKey STRENGTH = EffectKey.minecraft("strength");
    private static final EffectKey HARM = EffectKey.minecraft("instant_damage");
    private static final EffectKey POISON = EffectKey.minecraft("poison");

    private static PotionSnapshot potion(PotionForm form, Integer color, EffectInstance... effects) {
        return PotionSnapshot.of(form, Arrays.asList(effects), color, false);
    }

    private static EffectInstance e(EffectKey key, int amplifier, int ticks) {
        return EffectInstance.vanilla(key, amplifier, ticks);
    }

    private static RejectReason reason(MixOutcome outcome) {
        assertFalse(outcome.isMixed(), outcome.toString());
        assertFalse(outcome.result().isPresent());
        return outcome.reason().get();
    }

    private static PotionSnapshot result(MixOutcome outcome) {
        assertTrue(outcome.isMixed(), outcome.toString());
        assertFalse(outcome.reason().isPresent());
        assertTrue(outcome.effects().isEmpty());
        return outcome.result().get();
    }

    @Test
    void cautiousDefaults() {
        MixRules rules = MixRules.cautiousDefaults();
        assertEquals(MergeProfile.MAX, rules.profile());
        assertEquals(EnumSet.allOf(PotionForm.class), rules.forms());
        assertFalse(rules.allowRemix());
        assertEquals(new java.util.HashSet<>(Arrays.asList(HARM, POISON)), rules.blocked());
        assertTrue(rules.incompatible().isEmpty());
        assertEquals(MixLimits.CAUTIOUS, rules.limits());
    }

    @Test
    void mergesSharedEffectsAndKeepsOrder() {
        MixRules rules = MixRules.cautiousDefaults();
        PotionSnapshot mixed = result(rules.mix(
                potion(PotionForm.POTION, 0xFF0000, e(SPEED, 0, 3600), e(STRENGTH, 0, 1800)),
                potion(PotionForm.POTION, 0x0000FF, e(SLOWNESS, 0, 100), e(SPEED, 1, 1800))));
        assertEquals(Arrays.asList(e(SPEED, 1, 3600), e(STRENGTH, 0, 1800), e(SLOWNESS, 0, 100)),
                mixed.effects());
        assertTrue(mixed.mixed());
        assertEquals(PotionForm.POTION, mixed.form());
        assertEquals(0x7F007F, mixed.color().getAsInt());
    }

    @Test
    void classicProfileAmplifiesEqualLevelsWithinLimits() {
        MixRules rules = MixRules.builder().profile(MergeProfile.CLASSIC)
                .limits(MixLimits.of(2, 6000, 6)).build();
        PotionSnapshot mixed = result(rules.mix(
                potion(PotionForm.SPLASH, null, e(SPEED, 0, 3600)),
                potion(PotionForm.SPLASH, null, e(SPEED, 0, 3600))));
        assertEquals(Collections.singletonList(e(SPEED, 1, 6000)), mixed.effects());
        assertFalse(mixed.color().isPresent());
    }

    @Test
    void limitsClampLevelAndDuration() {
        MixRules rules = MixRules.builder().profile(MergeProfile.CLASSIC).build();
        PotionSnapshot mixed = result(rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 1, 9600)),
                potion(PotionForm.POTION, null, e(SPEED, 1, 9600))));
        assertEquals(Collections.singletonList(e(SPEED, 1, 9600)), mixed.effects());
        PotionSnapshot single = result(rules.mix(
                potion(PotionForm.POTION, null, e(STRENGTH, 4, 20000)),
                potion(PotionForm.POTION, null, e(SPEED, 0, 20))));
        assertEquals(e(STRENGTH, 1, 9600), single.effects().get(0));
    }

    @Test
    void tooManyEffectsIsRejected() {
        MixRules rules = MixRules.builder().limits(MixLimits.of(1, 9600, 2)).build();
        assertEquals(RejectReason.TOO_MANY_EFFECTS, reason(rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20), e(STRENGTH, 0, 20)),
                potion(PotionForm.POTION, null, e(SLOWNESS, 0, 20)))));
        result(rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20), e(STRENGTH, 0, 20)),
                potion(PotionForm.POTION, null, e(SPEED, 0, 20))));
    }

    @Test
    void blockedEffectsInEitherInput() {
        MixRules rules = MixRules.cautiousDefaults();
        MixOutcome outcome = rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)),
                potion(PotionForm.POTION, null, e(HARM, 0, 1), e(POISON, 0, 900)));
        assertEquals(RejectReason.BLOCKED_EFFECT, reason(outcome));
        assertEquals(Arrays.asList(HARM, POISON), outcome.effects());
        assertEquals(RejectReason.BLOCKED_EFFECT, reason(rules.mix(
                potion(PotionForm.POTION, null, e(POISON, 0, 900)),
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)))));
        MixRules open = MixRules.builder().blocked(Collections.<EffectKey>emptyList()).build();
        result(open.mix(potion(PotionForm.POTION, null, e(HARM, 0, 1)),
                potion(PotionForm.POTION, null, e(SPEED, 0, 20))));
    }

    @Test
    void incompatiblePairIsRejected() {
        MixRules rules = MixRules.builder().incompatible(SPEED, SLOWNESS).build();
        MixOutcome outcome = rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)),
                potion(PotionForm.POTION, null, e(SLOWNESS, 0, 20)));
        assertEquals(RejectReason.INCOMPATIBLE_EFFECTS, reason(outcome));
        assertEquals(Arrays.asList(SPEED, SLOWNESS), outcome.effects());
        assertEquals(1, rules.incompatible().size());
        assertThrows(IllegalArgumentException.class, () -> MixRules.builder().incompatible(SPEED, SPEED));
    }

    @Test
    void formsMustMatchAndBeAllowed() {
        MixRules rules = MixRules.builder().forms(EnumSet.of(PotionForm.POTION, PotionForm.SPLASH)).build();
        assertEquals(RejectReason.FORM_MISMATCH, reason(rules.mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)),
                potion(PotionForm.SPLASH, null, e(SPEED, 0, 20)))));
        assertEquals(RejectReason.FORM_NOT_ALLOWED, reason(rules.mix(
                potion(PotionForm.LINGERING, null, e(SPEED, 0, 20)),
                potion(PotionForm.LINGERING, null, e(SPEED, 0, 20)))));
        assertEquals(PotionForm.SPLASH, result(rules.mix(
                potion(PotionForm.SPLASH, null, e(SPEED, 0, 20)),
                potion(PotionForm.SPLASH, null, e(STRENGTH, 0, 20)))).form());
        assertThrows(IllegalArgumentException.class,
                () -> MixRules.builder().forms(Collections.<PotionForm>emptyList()).build());
    }

    @Test
    void remixIsForbiddenUnlessFlagged() {
        PotionSnapshot mixed = PotionSnapshot.of(PotionForm.POTION,
                Collections.singletonList(e(SPEED, 0, 20)), null, true);
        PotionSnapshot plain = potion(PotionForm.POTION, null, e(STRENGTH, 0, 20));
        assertEquals(RejectReason.ALREADY_MIXED, reason(MixRules.cautiousDefaults().mix(plain, mixed)));
        MixRules remix = MixRules.builder().allowRemix(true).build();
        assertTrue(remix.allowRemix());
        assertTrue(result(remix.mix(mixed, plain)).mixed());
    }

    @Test
    void potionsWithoutEffectsAreRejected() {
        PotionSnapshot water = PotionSnapshot.of(PotionForm.POTION,
                Collections.<EffectInstance>emptyList(), null, false);
        assertEquals(RejectReason.NO_EFFECTS, reason(MixRules.cautiousDefaults().mix(water,
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)))));
    }

    @Test
    void checkInputAcceptsSuitablePotion() {
        assertFalse(MixRules.cautiousDefaults().checkInput(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20))).isPresent());
        assertEquals(RejectReason.BLOCKED_EFFECT, MixRules.cautiousDefaults().checkInput(
                potion(PotionForm.POTION, null, e(POISON, 0, 20))).get().reason().get());
    }

    @Test
    void outcomeToString() {
        MixOutcome rejected = MixRules.builder().incompatible(SPEED, SLOWNESS).build().mix(
                potion(PotionForm.POTION, null, e(SPEED, 0, 20)),
                potion(PotionForm.POTION, null, e(SLOWNESS, 0, 20)));
        assertTrue(rejected.toString().startsWith("Rejected[INCOMPATIBLE_EFFECTS"));
        List<EffectInstance> effects = Collections.singletonList(e(SPEED, 0, 20));
        MixOutcome mixed = MixRules.cautiousDefaults().mix(
                PotionSnapshot.of(PotionForm.POTION, effects, null, false),
                PotionSnapshot.of(PotionForm.POTION, effects, null, false));
        assertTrue(mixed.toString().startsWith("Mixed"));
    }
}
