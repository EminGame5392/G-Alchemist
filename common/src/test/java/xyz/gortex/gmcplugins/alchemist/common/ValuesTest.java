// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ValuesTest {
    private static final EffectKey SPEED = EffectKey.minecraft("speed");

    @Test
    void effectKeyParsesAndValidates() {
        assertEquals("minecraft:speed", EffectKey.of("speed").value());
        assertEquals(EffectKey.of("minecraft:speed"), EffectKey.of(" speed "));
        EffectKey custom = EffectKey.of("myplugin:frost/bite");
        assertEquals("myplugin", custom.namespace());
        assertEquals("frost/bite", custom.path());
        assertEquals("myplugin:frost/bite", custom.toString());
        assertTrue(EffectKey.of("a:a").compareTo(EffectKey.of("a:b")) < 0);
        assertEquals(EffectKey.of("speed").hashCode(), SPEED.hashCode());
        assertNotEquals(SPEED, "minecraft:speed");
        assertThrows(IllegalArgumentException.class, () -> EffectKey.of(null));
        assertThrows(IllegalArgumentException.class, () -> EffectKey.of("HARM"));
        assertThrows(IllegalArgumentException.class, () -> EffectKey.of("minecraft:"));
    }

    @Test
    void effectInstanceValidatesAndForcesInstantDuration() {
        EffectInstance heal = EffectInstance.vanilla(EffectKey.minecraft("instant_health"), 1, 400);
        assertEquals(1, heal.durationTicks());
        assertTrue(heal.instant());
        assertFalse(EffectInstance.vanilla(SPEED, 0, 20).instant());
        assertThrows(IllegalArgumentException.class, () -> EffectInstance.vanilla(SPEED, -1, 20));
        assertThrows(IllegalArgumentException.class, () -> EffectInstance.vanilla(SPEED, 256, 20));
        assertThrows(IllegalArgumentException.class, () -> EffectInstance.vanilla(SPEED, 0, 0));
        EffectInstance custom = EffectInstance.of(SPEED, 2, 100, true, false, false);
        assertTrue(custom.ambient());
        assertFalse(custom.particles());
        assertFalse(custom.icon());
        assertEquals(custom, EffectInstance.of(SPEED, 2, 100, true, false, false));
        assertEquals(custom.hashCode(), EffectInstance.of(SPEED, 2, 100, true, false, false).hashCode());
        assertNotEquals(custom, custom.withAmplifier(1));
        assertNotEquals(custom, custom.withDuration(99));
        assertNotEquals(custom, EffectInstance.of(SPEED, 2, 100, false, false, false));
        assertNotEquals(custom, "x");
        assertEquals("minecraft:speed[2,100t]", custom.toString());
    }

    @Test
    void snapshotCollapsesDuplicatesToStrongest() {
        PotionSnapshot potion = PotionSnapshot.of(PotionForm.POTION, Arrays.asList(
                EffectInstance.vanilla(SPEED, 0, 9600),
                EffectInstance.vanilla(SPEED, 1, 1800),
                EffectInstance.vanilla(SPEED, 1, 900)), 0x7CAFC6, false);
        assertEquals(Collections.singletonList(EffectInstance.vanilla(SPEED, 1, 1800)), potion.effects());
        assertEquals(OptionalInt.of(0x7CAFC6), potion.color());
        assertFalse(potion.mixed());
        PotionSnapshot longer = PotionSnapshot.of(PotionForm.POTION, Arrays.asList(
                EffectInstance.vanilla(SPEED, 1, 900), EffectInstance.vanilla(SPEED, 1, 1800)), null, true);
        assertEquals(1800, longer.effects().get(0).durationTicks());
        assertFalse(longer.color().isPresent());
        assertTrue(longer.toString().endsWith("*"));
    }

    @Test
    void snapshotValidation() {
        assertThrows(IllegalArgumentException.class,
                () -> PotionSnapshot.of(PotionForm.POTION, Collections.<EffectInstance>emptyList(), 0x1000000, false));
        assertThrows(IllegalArgumentException.class,
                () -> PotionSnapshot.of(PotionForm.POTION, Collections.<EffectInstance>emptyList(), -1, false));
        assertThrows(NullPointerException.class,
                () -> PotionSnapshot.of(null, Collections.<EffectInstance>emptyList(), null, false));
        PotionSnapshot a = PotionSnapshot.of(PotionForm.SPLASH, Collections.<EffectInstance>emptyList(), 1, false);
        assertEquals(a, PotionSnapshot.of(PotionForm.SPLASH, Collections.<EffectInstance>emptyList(), 1, false));
        assertEquals(a.hashCode(),
                PotionSnapshot.of(PotionForm.SPLASH, Collections.<EffectInstance>emptyList(), 1, false).hashCode());
        assertNotEquals(a, PotionSnapshot.of(PotionForm.SPLASH, Collections.<EffectInstance>emptyList(), 1, true));
        assertNotEquals(a, "x");
    }

    @Test
    void formsParseConfigKeys() {
        assertEquals(PotionForm.SPLASH, PotionForm.fromConfigKey("splash_potion"));
        assertEquals(PotionForm.LINGERING, PotionForm.fromConfigKey("minecraft:LINGERING_POTION"));
        assertEquals("minecraft:potion", PotionForm.POTION.materialId());
        assertThrows(IllegalArgumentException.class, () -> PotionForm.fromConfigKey("tipped_arrow"));
        assertThrows(IllegalArgumentException.class, () -> PotionForm.fromConfigKey(null));
    }

    @Test
    void lingeringAppliesQuarterOfDrinkDuration() {
        EffectKey heal = EffectKey.minecraft("instant_health");
        assertEquals(900, PotionForm.LINGERING.appliedTicks(SPEED, 3600));
        assertEquals(1, PotionForm.LINGERING.appliedTicks(SPEED, 3));
        assertEquals(3600, PotionForm.LINGERING.drinkTicks(SPEED, 900));
        assertEquals(Integer.MAX_VALUE, PotionForm.LINGERING.drinkTicks(SPEED, Integer.MAX_VALUE / 2));
        assertEquals(1, PotionForm.LINGERING.appliedTicks(heal, 1));
        assertEquals(1, PotionForm.LINGERING.drinkTicks(heal, 1));
        assertEquals(3600, PotionForm.POTION.appliedTicks(SPEED, 3600));
        assertEquals(3600, PotionForm.SPLASH.drinkTicks(SPEED, 3600));
    }

    @Test
    void colorsBlend() {
        assertNull(Colors.blend(OptionalInt.empty(), OptionalInt.empty()));
        assertEquals(0x102030, Colors.blend(OptionalInt.of(0x102030), OptionalInt.empty()));
        assertEquals(0x102030, Colors.blend(OptionalInt.empty(), OptionalInt.of(0x102030)));
        assertEquals(0x7F7F7F, Colors.blend(OptionalInt.of(0xFFFFFF), OptionalInt.of(0x000000)));
        assertEquals(0x806040, Colors.blend(OptionalInt.of(0xFF0000), OptionalInt.of(0x02C081)));
    }

    @Test
    void limitsValidate() {
        assertEquals(1, MixLimits.CAUTIOUS.maxAmplifier());
        assertEquals(9600, MixLimits.CAUTIOUS.maxDurationTicks());
        assertEquals(6, MixLimits.CAUTIOUS.maxEffects());
        assertThrows(IllegalArgumentException.class, () -> MixLimits.of(-1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> MixLimits.of(256, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> MixLimits.of(0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> MixLimits.of(0, 1, 0));
    }
}
