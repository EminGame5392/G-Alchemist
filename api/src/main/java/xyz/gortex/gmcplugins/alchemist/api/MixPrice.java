// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Material;

/**
 * Неизменяемая цена одного смешивания по всем источникам: уровни опыта, очки опыта,
 * предметы и деньги через Vault. Нулевое значение источника означает, что он не списывается.
 */
public final class MixPrice {
    /** Бесплатное смешивание. */
    public static final MixPrice FREE = new MixPrice(0, 0, Collections.<Material, Integer>emptyMap(), BigDecimal.ZERO);

    private final int experienceLevels;
    private final int experiencePoints;
    private final Map<Material, Integer> items;
    private final BigDecimal money;

    private MixPrice(int experienceLevels, int experiencePoints, Map<Material, Integer> items, BigDecimal money) {
        if (experienceLevels < 0 || experiencePoints < 0) {
            throw new IllegalArgumentException("experience must not be negative");
        }
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(money, "money");
        if (money.signum() < 0) {
            throw new IllegalArgumentException("money must not be negative: " + money);
        }
        Map<Material, Integer> copy = items.isEmpty()
                ? new EnumMap<Material, Integer>(Material.class)
                : new EnumMap<>(items);
        for (Map.Entry<Material, Integer> entry : copy.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "item material");
            if (entry.getValue() == null || entry.getValue() < 1) {
                throw new IllegalArgumentException("item amount must be positive: " + entry.getKey());
            }
        }
        this.experienceLevels = experienceLevels;
        this.experiencePoints = experiencePoints;
        this.items = Collections.unmodifiableMap(copy);
        this.money = money;
    }

    /**
     * @param items предметы и их количество (каждое больше нуля)
     * @throws IllegalArgumentException при отрицательных значениях или нулевом количестве предмета
     */
    public static MixPrice of(int experienceLevels, int experiencePoints, Map<Material, Integer> items,
                              BigDecimal money) {
        return new MixPrice(experienceLevels, experiencePoints, items, money);
    }

    public int getExperienceLevels() {
        return experienceLevels;
    }

    public int getExperiencePoints() {
        return experiencePoints;
    }

    /** @return неизменяемая карта предметов */
    public Map<Material, Integer> getItems() {
        return items;
    }

    public BigDecimal getMoney() {
        return money;
    }

    public boolean isFree() {
        return experienceLevels == 0 && experiencePoints == 0 && items.isEmpty() && money.signum() == 0;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof MixPrice)) {
            return false;
        }
        MixPrice that = (MixPrice) other;
        return experienceLevels == that.experienceLevels && experiencePoints == that.experiencePoints
                && items.equals(that.items) && money.compareTo(that.money) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(experienceLevels, experiencePoints, items, money.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return "MixPrice{levels=" + experienceLevels + ", points=" + experiencePoints + ", items=" + items
                + ", money=" + money.toPlainString() + "}";
    }
}
