// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MergeProfileTest {
    private static final EffectKey SPEED = EffectKey.minecraft("speed");
    private static final EffectKey HEAL = EffectKey.minecraft("instant_health");

    private static EffectInstance speed(int amplifier, int ticks) {
        return EffectInstance.vanilla(SPEED, amplifier, ticks);
    }

    @Test
    void classic() {
        assertEquals(speed(1, 7200), MergeProfile.CLASSIC.merge(speed(0, 3600), speed(0, 3600)));
        assertEquals(speed(2, 5400), MergeProfile.CLASSIC.merge(speed(0, 3600), speed(2, 1800)));
    }

    @Test
    void max() {
        assertEquals(speed(0, 3600), MergeProfile.MAX.merge(speed(0, 3600), speed(0, 3600)));
        assertEquals(speed(2, 3600), MergeProfile.MAX.merge(speed(0, 3600), speed(2, 1800)));
    }

    @Test
    void sumDuration() {
        assertEquals(speed(0, 7200), MergeProfile.SUM_DURATION.merge(speed(0, 3600), speed(0, 3600)));
        assertEquals(speed(2, 5400), MergeProfile.SUM_DURATION.merge(speed(0, 3600), speed(2, 1800)));
    }

    @Test
    void instantEffectsKeepOneTick() {
        EffectInstance heal = EffectInstance.vanilla(HEAL, 0, 1);
        assertEquals(EffectInstance.vanilla(HEAL, 1, 1), MergeProfile.CLASSIC.merge(heal, heal));
    }

    @Test
    void overflowIsBounded() {
        EffectInstance huge = speed(255, Integer.MAX_VALUE);
        EffectInstance merged = MergeProfile.CLASSIC.merge(huge, huge);
        assertEquals(255, merged.amplifier());
        assertEquals(Integer.MAX_VALUE, merged.durationTicks());
    }

    @Test
    void flagsCombine() {
        EffectInstance ambient = EffectInstance.of(SPEED, 0, 20, true, false, false);
        EffectInstance visible = EffectInstance.of(SPEED, 0, 20, false, true, true);
        EffectInstance merged = MergeProfile.MAX.merge(ambient, visible);
        assertFalse(merged.ambient());
        assertTrue(merged.particles());
        assertTrue(merged.icon());
        assertTrue(MergeProfile.MAX.merge(ambient, ambient).ambient());
    }

    @Test
    void differentKeysAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> MergeProfile.MAX.merge(speed(0, 20), EffectInstance.vanilla(HEAL, 0, 1)));
    }

    @Test
    void configKeys() {
        assertEquals(MergeProfile.SUM_DURATION, MergeProfile.fromConfigKey(" Sum-Duration "));
        assertEquals("classic", MergeProfile.CLASSIC.configKey());
        assertThrows(IllegalArgumentException.class, () -> MergeProfile.fromConfigKey("average"));
        assertThrows(IllegalArgumentException.class, () -> MergeProfile.fromConfigKey(null));
    }
}
