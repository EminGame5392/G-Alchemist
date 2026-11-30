// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class VanillaPotionTableTest {

    @ParameterizedTest(name = "{0} ext={1} up={2}")
    @CsvSource({
            // тип, extended, upgraded, эффект, уровень, тики
            "NIGHT_VISION, false, false, night_vision, 0, 3600",
            "NIGHT_VISION, true, false, night_vision, 0, 9600",
            "INVISIBILITY, false, false, invisibility, 0, 3600",
            "INVISIBILITY, true, false, invisibility, 0, 9600",
            "JUMP, false, false, jump_boost, 0, 3600",
            "JUMP, true, false, jump_boost, 0, 9600",
            "JUMP, false, true, jump_boost, 1, 1800",
            "FIRE_RESISTANCE, false, false, fire_resistance, 0, 3600",
            "FIRE_RESISTANCE, true, false, fire_resistance, 0, 9600",
            "SPEED, false, false, speed, 0, 3600",
            "SPEED, true, false, speed, 0, 9600",
            "SPEED, false, true, speed, 1, 1800",
            "SLOWNESS, false, false, slowness, 0, 1800",
            "SLOWNESS, true, false, slowness, 0, 4800",
            "SLOWNESS, false, true, slowness, 3, 400",
            "WATER_BREATHING, false, false, water_breathing, 0, 3600",
            "WATER_BREATHING, true, false, water_breathing, 0, 9600",
            "INSTANT_HEAL, false, false, instant_health, 0, 1",
            "INSTANT_HEAL, false, true, instant_health, 1, 1",
            "INSTANT_DAMAGE, false, false, instant_damage, 0, 1",
            "INSTANT_DAMAGE, false, true, instant_damage, 1, 1",
            "POISON, false, false, poison, 0, 900",
            "POISON, true, false, poison, 0, 1800",
            "POISON, false, true, poison, 1, 432",
            "REGEN, false, false, regeneration, 0, 900",
            "REGEN, true, false, regeneration, 0, 1800",
            "REGEN, false, true, regeneration, 1, 450",
            "STRENGTH, false, false, strength, 0, 3600",
            "STRENGTH, true, false, strength, 0, 9600",
            "STRENGTH, false, true, strength, 1, 1800",
            "WEAKNESS, false, false, weakness, 0, 1800",
            "WEAKNESS, true, false, weakness, 0, 4800",
            "LUCK, false, false, luck, 0, 6000",
            "SLOW_FALLING, false, false, slow_falling, 0, 1800",
            "SLOW_FALLING, true, false, slow_falling, 0, 4800",
    })
    void singleEffectPotions(String type, boolean extended, boolean upgraded, String effect, int amplifier,
                             int ticks) {
        List<EffectInstance> effects = VanillaPotionTable.effects(type, extended, upgraded).get();
        assertEquals(1, effects.size());
        assertEquals(EffectInstance.vanilla(EffectKey.minecraft(effect), amplifier, ticks), effects.get(0));
    }

    @Test
    void turtleMasterKeepsBothEffects() {
        assertEquals(
                java.util.Arrays.asList(
                        EffectInstance.vanilla(EffectKey.minecraft("slowness"), 3, 400),
                        EffectInstance.vanilla(EffectKey.minecraft("resistance"), 2, 400)),
                VanillaPotionTable.effects("TURTLE_MASTER", false, false).get());
        assertEquals(800, VanillaPotionTable.effects("TURTLE_MASTER", true, false).get().get(1).durationTicks());
        List<EffectInstance> strong = VanillaPotionTable.effects("TURTLE_MASTER", false, true).get();
        assertEquals(5, strong.get(0).amplifier());
        assertEquals(3, strong.get(1).amplifier());
    }

    @Test
    void basePotionsWithoutEffects() {
        for (String type : new String[] {"WATER", "MUNDANE", "THICK", "AWKWARD", "UNCRAFTABLE"}) {
            assertTrue(VanillaPotionTable.effects(type, false, false).get().isEmpty(), type);
        }
    }

    @Test
    void lowercaseTypeIsAccepted() {
        assertTrue(VanillaPotionTable.effects("speed", false, false).isPresent());
    }

    @Test
    void unknownCombinationsAreEmpty() {
        assertFalse(VanillaPotionTable.effects("LUCK", true, false).isPresent());
        assertFalse(VanillaPotionTable.effects("NIGHT_VISION", false, true).isPresent());
        assertFalse(VanillaPotionTable.effects("SPEED", true, true).isPresent());
        assertFalse(VanillaPotionTable.effects("HASTE", false, false).isPresent());
        assertFalse(VanillaPotionTable.effects(null, false, false).isPresent());
    }
}
