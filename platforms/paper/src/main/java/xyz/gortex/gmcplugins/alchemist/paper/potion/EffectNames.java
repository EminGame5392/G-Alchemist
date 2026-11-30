// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;

/**
 * Соответствие имён {@code PotionEffectType} Bukkit 1.16 и namespaced ключей Minecraft.
 * В 1.16 у типа эффекта нет {@code getKey()}, а имена расходятся с ключами
 * (например {@code HARM} — это {@code minecraft:instant_damage}; дефект №5 SeeAlchemist).
 */
public final class EffectNames {
    private static final Map<String, EffectKey> BY_NAME;
    private static final Map<EffectKey, String> BY_KEY;

    static {
        String[][] pairs = {
                {"SPEED", "speed"},
                {"SLOW", "slowness"},
                {"FAST_DIGGING", "haste"},
                {"SLOW_DIGGING", "mining_fatigue"},
                {"INCREASE_DAMAGE", "strength"},
                {"HEAL", "instant_health"},
                {"HARM", "instant_damage"},
                {"JUMP", "jump_boost"},
                {"CONFUSION", "nausea"},
                {"REGENERATION", "regeneration"},
                {"DAMAGE_RESISTANCE", "resistance"},
                {"FIRE_RESISTANCE", "fire_resistance"},
                {"WATER_BREATHING", "water_breathing"},
                {"INVISIBILITY", "invisibility"},
                {"BLINDNESS", "blindness"},
                {"NIGHT_VISION", "night_vision"},
                {"HUNGER", "hunger"},
                {"WEAKNESS", "weakness"},
                {"POISON", "poison"},
                {"WITHER", "wither"},
                {"HEALTH_BOOST", "health_boost"},
                {"ABSORPTION", "absorption"},
                {"SATURATION", "saturation"},
                {"GLOWING", "glowing"},
                {"LEVITATION", "levitation"},
                {"LUCK", "luck"},
                {"UNLUCK", "unluck"},
                {"SLOW_FALLING", "slow_falling"},
                {"CONDUIT_POWER", "conduit_power"},
                {"DOLPHINS_GRACE", "dolphins_grace"},
                {"BAD_OMEN", "bad_omen"},
                {"HERO_OF_THE_VILLAGE", "hero_of_the_village"},
        };
        Map<String, EffectKey> byName = new HashMap<>();
        Map<EffectKey, String> byKey = new HashMap<>();
        for (String[] pair : pairs) {
            EffectKey key = EffectKey.minecraft(pair[1]);
            byName.put(pair[0], key);
            byKey.put(key, pair[0]);
        }
        BY_NAME = Collections.unmodifiableMap(byName);
        BY_KEY = Collections.unmodifiableMap(byKey);
    }

    private EffectNames() {
    }

    public static Optional<EffectKey> key(String bukkitName) {
        return bukkitName == null ? Optional.<EffectKey>empty()
                : Optional.ofNullable(BY_NAME.get(bukkitName.toUpperCase(Locale.ROOT)));
    }

    public static Optional<String> bukkitName(EffectKey key) {
        return Optional.ofNullable(BY_KEY.get(key));
    }

    /** Все 32 эффекта Java 1.16. */
    public static int size() {
        return BY_NAME.size();
    }
}
