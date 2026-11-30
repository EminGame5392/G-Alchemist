// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Данные зелья в терминах Bukkit 1.16 без Bukkit-типов: material, base potion data, custom effects,
 * цвет и версия PDC-маркера. Мост между {@code ItemStack} и {@link PotionCodec}.
 */
public final class RawPotion {
    private final String material;
    private final String baseType;
    private final boolean extended;
    private final boolean upgraded;
    private final List<RawEffect> customEffects;
    private final Integer color;
    private final Integer markerVersion;

    public RawPotion(String material, String baseType, boolean extended, boolean upgraded,
                     List<RawEffect> customEffects, Integer color, Integer markerVersion) {
        this.material = Objects.requireNonNull(material, "material");
        this.baseType = Objects.requireNonNull(baseType, "baseType");
        this.extended = extended;
        this.upgraded = upgraded;
        this.customEffects = Collections.unmodifiableList(new ArrayList<>(customEffects));
        this.color = color;
        this.markerVersion = markerVersion;
    }

    /** Имя {@code Material}, например {@code SPLASH_POTION}. */
    public String material() {
        return material;
    }

    /** Имя {@code PotionType} базы. */
    public String baseType() {
        return baseType;
    }

    public boolean extended() {
        return extended;
    }

    public boolean upgraded() {
        return upgraded;
    }

    public List<RawEffect> customEffects() {
        return customEffects;
    }

    /** @return цвет 0xRRGGBB или {@code null} */
    public Integer color() {
        return color;
    }

    /** @return версия маркера {@code galchemist:mix} или {@code null} для обычного зелья */
    public Integer markerVersion() {
        return markerVersion;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof RawPotion)) {
            return false;
        }
        RawPotion that = (RawPotion) other;
        return material.equals(that.material) && baseType.equals(that.baseType) && extended == that.extended
                && upgraded == that.upgraded && customEffects.equals(that.customEffects)
                && Objects.equals(color, that.color) && Objects.equals(markerVersion, that.markerVersion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(material, baseType, extended, upgraded, customEffects, color, markerVersion);
    }

    @Override
    public String toString() {
        return material + "/" + baseType + (extended ? "+" : "") + (upgraded ? "II" : "") + customEffects
                + (markerVersion == null ? "" : "#mix" + markerVersion);
    }

    /** Custom effect зелья: имя {@code PotionEffectType} Bukkit 1.16 и параметры. */
    public static final class RawEffect {
        private final String type;
        private final int amplifier;
        private final int durationTicks;
        private final boolean ambient;
        private final boolean particles;
        private final boolean icon;

        public RawEffect(String type, int amplifier, int durationTicks, boolean ambient, boolean particles,
                         boolean icon) {
            this.type = Objects.requireNonNull(type, "type");
            this.amplifier = amplifier;
            this.durationTicks = durationTicks;
            this.ambient = ambient;
            this.particles = particles;
            this.icon = icon;
        }

        public String type() {
            return type;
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

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof RawEffect)) {
                return false;
            }
            RawEffect that = (RawEffect) other;
            return type.equals(that.type) && amplifier == that.amplifier && durationTicks == that.durationTicks
                    && ambient == that.ambient && particles == that.particles && icon == that.icon;
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, amplifier, durationTicks, ambient, particles, icon);
        }

        @Override
        public String toString() {
            return type + "[" + amplifier + "," + durationTicks + "t]";
        }
    }
}
