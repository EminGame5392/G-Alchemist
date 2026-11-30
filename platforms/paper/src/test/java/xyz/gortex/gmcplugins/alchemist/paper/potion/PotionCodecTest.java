// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.common.EffectInstance;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.common.RejectReason;

class PotionCodecTest {
    private static final List<RawPotion.RawEffect> NONE = Collections.emptyList();

    private static RawPotion raw(String material, String base, boolean extended, boolean upgraded,
                                 List<RawPotion.RawEffect> custom, Integer marker) {
        return new RawPotion(material, base, extended, upgraded, custom, null, marker);
    }

    @Test
    void decodesBasePotionByForm() {
        PotionSnapshot speed = PotionCodec.decode(raw("SPLASH_POTION", "SPEED", false, true, NONE, null)).get();
        assertEquals(PotionForm.SPLASH, speed.form());
        assertEquals(Collections.singletonList(EffectInstance.vanilla(EffectKey.minecraft("speed"), 1, 1800)),
                speed.effects());
        assertFalse(speed.mixed());
        assertEquals(PotionForm.POTION,
                PotionCodec.decode(raw("POTION", "LUCK", false, false, NONE, null)).get().form());
        assertEquals(PotionForm.LINGERING,
                PotionCodec.decode(raw("LINGERING_POTION", "REGEN", true, false, NONE, null)).get().form());
    }

    @Test
    void harmIsInstantDamageSoItIsBlocked() {
        PotionSnapshot custom = PotionCodec.decode(raw("POTION", "WATER", false, false,
                Collections.singletonList(new RawPotion.RawEffect("HARM", 1, 1, false, true, true)), null)).get();
        assertEquals(EffectKey.minecraft("instant_damage"), custom.effects().get(0).key());
        PotionSnapshot speed = PotionCodec.decode(raw("POTION", "SPEED", false, false, NONE, null)).get();
        assertEquals(RejectReason.BLOCKED_EFFECT,
                MixRules.cautiousDefaults().mix(speed, custom).reason().get());
    }

    @Test
    void combinesBaseAndCustomEffectsAndColor() {
        RawPotion source = new RawPotion("POTION", "SPEED", false, false, Arrays.asList(
                new RawPotion.RawEffect("increase_damage", 0, 600, true, false, false)), 0x123456, null);
        PotionSnapshot potion = PotionCodec.decode(source).get();
        assertEquals(2, potion.effects().size());
        assertEquals(EffectInstance.of(EffectKey.minecraft("strength"), 0, 600, true, false, false),
                potion.effects().get(1));
        assertEquals(0x123456, potion.color().getAsInt());
    }

    @Test
    void anyMarkerVersionMeansMixed() {
        assertTrue(PotionCodec.decode(raw("POTION", "UNCRAFTABLE", false, false,
                Collections.singletonList(new RawPotion.RawEffect("SPEED", 0, 20, false, true, true)), 1))
                .get().mixed());
        assertTrue(PotionCodec.decode(raw("POTION", "UNCRAFTABLE", false, false, NONE, 99)).get().mixed());
    }

    @Test
    void unsupportedItemsAreNotDecoded() {
        assertFalse(PotionCodec.decode(raw("TIPPED_ARROW", "SPEED", false, false, NONE, null)).isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "SPEED", true, true, NONE, null)).isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "FUTURE", false, false, NONE, null)).isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "WATER", false, false,
                Collections.singletonList(new RawPotion.RawEffect("DARKNESS", 0, 20, false, true, true)), null))
                .isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "WATER", false, false,
                Collections.singletonList(new RawPotion.RawEffect("SPEED", 0, 0, false, true, true)), null))
                .isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "WATER", false, false,
                Collections.singletonList(new RawPotion.RawEffect("SPEED", -1, 20, false, true, true)), null))
                .isPresent());
        assertFalse(PotionCodec.decode(raw("POTION", "WATER", false, false,
                Collections.singletonList(new RawPotion.RawEffect("SPEED", 256, 20, false, true, true)), null))
                .isPresent());
    }

    @Test
    void encodesResultAndDecodesItBack() {
        PotionSnapshot first = PotionCodec.decode(new RawPotion("SPLASH_POTION", "SPEED", false, false, NONE,
                0xFF0000, null)).get();
        PotionSnapshot second = PotionCodec.decode(new RawPotion("SPLASH_POTION", "TURTLE_MASTER", false, false,
                NONE, 0x0000FF, null)).get();
        PotionSnapshot result = MixRules.cautiousDefaults().mix(first, second).result().get();
        RawPotion encoded = PotionCodec.encodeResult(result);
        assertEquals("SPLASH_POTION", encoded.material());
        assertEquals("UNCRAFTABLE", encoded.baseType());
        assertFalse(encoded.extended());
        assertFalse(encoded.upgraded());
        assertEquals(Integer.valueOf(PotionCodec.MARKER_VERSION), encoded.markerVersion());
        assertEquals(Integer.valueOf(0x7F007F), encoded.color());
        assertEquals(Arrays.asList("SPEED", "SLOW", "DAMAGE_RESISTANCE"), Arrays.asList(
                encoded.customEffects().get(0).type(), encoded.customEffects().get(1).type(),
                encoded.customEffects().get(2).type()));
        assertEquals(1, encoded.customEffects().get(1).amplifier());
        assertEquals(result, PotionCodec.decode(encoded).get());
    }

    @Test
    void resultWithoutColorAndPlainForms() {
        PotionSnapshot lingering = PotionSnapshot.of(PotionForm.LINGERING,
                Collections.singletonList(EffectInstance.vanilla(EffectKey.minecraft("luck"), 0, 20)), null, true);
        RawPotion encoded = PotionCodec.encodeResult(lingering);
        assertEquals("LINGERING_POTION", encoded.material());
        assertEquals(null, encoded.color());
        assertEquals("POTION", PotionCodec.encodeResult(PotionSnapshot.of(PotionForm.POTION,
                lingering.effects(), null, true)).material());
    }

    @Test
    void lingeringStoresCloudDurationAndReadsDrinkDuration() {
        PotionSnapshot mixed = PotionSnapshot.of(PotionForm.LINGERING, Arrays.asList(
                EffectInstance.vanilla(EffectKey.minecraft("speed"), 0, 3600),
                EffectInstance.vanilla(EffectKey.minecraft("instant_health"), 0, 1)), null, true);
        RawPotion encoded = PotionCodec.encodeResult(mixed);
        for (RawPotion.RawEffect effect : encoded.customEffects()) {
            assertEquals("SPEED".equals(effect.type()) ? 900 : 1, effect.durationTicks(), effect.type());
        }
        assertEquals(mixed, PotionCodec.decode(encoded).get());
        // Ванильное lingering: база берётся из таблицы, это уже длительность питья.
        assertEquals(3600, PotionCodec.decode(raw("LINGERING_POTION", "SPEED", false, false, NONE, null)).get()
                .effects().get(0).durationTicks());
        PotionSnapshot splash = PotionSnapshot.of(PotionForm.SPLASH, mixed.effects(), null, true);
        assertEquals(3600, PotionCodec.encodeResult(splash).customEffects().stream()
                .filter(effect -> "SPEED".equals(effect.type())).findFirst().get().durationTicks());
    }

    @Test
    void unknownEffectCannotBeEncoded() {
        PotionSnapshot foreign = PotionSnapshot.of(PotionForm.POTION,
                Collections.singletonList(EffectInstance.vanilla(EffectKey.of("other:frost"), 0, 20)), null, true);
        assertThrows(IllegalArgumentException.class, () -> PotionCodec.encodeResult(foreign));
    }

    @Test
    void effectNamesCoverAllOf116() {
        assertEquals(32, EffectNames.size());
        assertEquals("HARM", EffectNames.bukkitName(EffectKey.minecraft("instant_damage")).get());
        assertEquals(EffectKey.minecraft("resistance"), EffectNames.key("damage_resistance").get());
        assertFalse(EffectNames.key(null).isPresent());
        assertFalse(EffectNames.key("DARKNESS").isPresent());
        assertFalse(EffectNames.bukkitName(EffectKey.of("x:y")).isPresent());
    }

    @Test
    void rawValues() {
        RawPotion.RawEffect effect = new RawPotion.RawEffect("SPEED", 1, 20, false, true, false);
        assertEquals(effect, new RawPotion.RawEffect("SPEED", 1, 20, false, true, false));
        assertEquals(effect.hashCode(), new RawPotion.RawEffect("SPEED", 1, 20, false, true, false).hashCode());
        assertNotEquals(effect, new RawPotion.RawEffect("SPEED", 1, 20, false, true, true));
        assertNotEquals(effect, "x");
        assertEquals("SPEED[1,20t]", effect.toString());
        RawPotion potion = new RawPotion("POTION", "SPEED", true, false, Collections.singletonList(effect), 5, 1);
        assertEquals(potion, new RawPotion("POTION", "SPEED", true, false, Collections.singletonList(effect), 5, 1));
        assertEquals(potion.hashCode(),
                new RawPotion("POTION", "SPEED", true, false, Collections.singletonList(effect), 5, 1).hashCode());
        assertNotEquals(potion, new RawPotion("POTION", "SPEED", true, false, NONE, 5, 1));
        assertNotEquals(potion, "x");
        assertEquals("POTION/SPEED+[SPEED[1,20t]]#mix1", potion.toString());
        assertEquals("POTION/SPEEDII[]", new RawPotion("POTION", "SPEED", false, true, NONE, null, null).toString());
        assertTrue(effect.particles());
        assertFalse(effect.ambient());
        assertFalse(effect.icon());
    }
}
