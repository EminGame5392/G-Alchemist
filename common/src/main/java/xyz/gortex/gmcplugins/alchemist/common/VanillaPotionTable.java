// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Эффекты базовых зелий Java Edition 1.16 по имени {@code PotionType} Bukkit и флагам
 * extended/upgraded. Длительности — для питья. Splash совпадает с питьём, lingering
 * делит длительность сама игра. Значения сверяются на стенде.
 */
public final class VanillaPotionTable {
    private static final int SECOND = 20;
    private static final Map<String, List<EffectInstance>> TABLE = new HashMap<>();

    static {
        for (String empty : new String[] {"UNCRAFTABLE", "WATER", "MUNDANE", "THICK", "AWKWARD"}) {
            put(empty, Variant.BASE);
        }
        standard("NIGHT_VISION", "night_vision", 180, 480, 0);
        standard("INVISIBILITY", "invisibility", 180, 480, 0);
        standard("JUMP", "jump_boost", 180, 480, 90);
        standard("FIRE_RESISTANCE", "fire_resistance", 180, 480, 0);
        standard("SPEED", "speed", 180, 480, 90);
        standard("SLOWNESS", "slowness", 90, 240, 0);
        put("SLOWNESS", Variant.UPGRADED, effect("slowness", 3, 20));
        standard("WATER_BREATHING", "water_breathing", 180, 480, 0);
        put("INSTANT_HEAL", Variant.BASE, effect("instant_health", 0, 1));
        put("INSTANT_HEAL", Variant.UPGRADED, effect("instant_health", 1, 1));
        put("INSTANT_DAMAGE", Variant.BASE, effect("instant_damage", 0, 1));
        put("INSTANT_DAMAGE", Variant.UPGRADED, effect("instant_damage", 1, 1));
        standard("POISON", "poison", 45, 90, 0);
        put("POISON", Variant.UPGRADED, EffectInstance.vanilla(EffectKey.minecraft("poison"), 1, 432));
        standard("REGEN", "regeneration", 45, 90, 0);
        put("REGEN", Variant.UPGRADED, EffectInstance.vanilla(EffectKey.minecraft("regeneration"), 1, 450));
        standard("STRENGTH", "strength", 180, 480, 90);
        standard("WEAKNESS", "weakness", 90, 240, 0);
        put("LUCK", Variant.BASE, effect("luck", 0, 300));
        put("TURTLE_MASTER", Variant.BASE, effect("slowness", 3, 20), effect("resistance", 2, 20));
        put("TURTLE_MASTER", Variant.EXTENDED, effect("slowness", 3, 40), effect("resistance", 2, 40));
        put("TURTLE_MASTER", Variant.UPGRADED, effect("slowness", 5, 20), effect("resistance", 3, 20));
        standard("SLOW_FALLING", "slow_falling", 90, 240, 0);
    }

    private VanillaPotionTable() {
    }

    /**
     * Эффекты базового зелья. Пустой результат означает неизвестную комбинацию: тип не существует
     * в 1.16 или у него нет такого варианта.
     */
    public static Optional<List<EffectInstance>> effects(String potionType, boolean extended, boolean upgraded) {
        if (potionType == null || (extended && upgraded)) {
            return Optional.empty();
        }
        Variant variant = extended ? Variant.EXTENDED : upgraded ? Variant.UPGRADED : Variant.BASE;
        return Optional.ofNullable(TABLE.get(potionType.toUpperCase(Locale.ROOT) + '/' + variant));
    }

    private static void standard(String type, String key, int baseSeconds, int extendedSeconds,
                                 int upgradedSeconds) {
        put(type, Variant.BASE, effect(key, 0, baseSeconds));
        put(type, Variant.EXTENDED, effect(key, 0, extendedSeconds));
        if (upgradedSeconds > 0) {
            put(type, Variant.UPGRADED, effect(key, 1, upgradedSeconds));
        }
    }

    private static EffectInstance effect(String key, int amplifier, int seconds) {
        return EffectInstance.vanilla(EffectKey.minecraft(key), amplifier, seconds * SECOND);
    }

    private static void put(String type, Variant variant, EffectInstance... effects) {
        TABLE.put(type + '/' + variant, Collections.unmodifiableList(Arrays.asList(effects)));
    }

    private enum Variant {
        BASE,
        EXTENDED,
        UPGRADED
    }
}
