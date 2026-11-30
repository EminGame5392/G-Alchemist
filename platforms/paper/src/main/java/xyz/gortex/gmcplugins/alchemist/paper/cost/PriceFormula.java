// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Material;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.CostFormula;

/**
 * Цена из конфига: для каждого источника своя формула {@code base + per-effect × n} (Р12).
 * Пустая формула (без источников) означает бесплатное смешивание.
 */
public final class PriceFormula {
    public static final PriceFormula FREE = new PriceFormula(null, null, Collections.<Material, CostFormula>emptyMap(),
            null);

    private final CostFormula levels;
    private final CostFormula points;
    private final Map<Material, CostFormula> items;
    private final CostFormula money;

    private PriceFormula(CostFormula levels, CostFormula points, Map<Material, CostFormula> items,
                         CostFormula money) {
        this.levels = requireWhole(levels, "experience levels");
        this.points = requireWhole(points, "experience points");
        Map<Material, CostFormula> copy = new EnumMap<>(Material.class);
        for (Map.Entry<Material, CostFormula> entry : items.entrySet()) {
            copy.put(Objects.requireNonNull(entry.getKey(), "material"), requireWhole(entry.getValue(), "items"));
        }
        this.items = Collections.unmodifiableMap(copy);
        this.money = money;
    }

    /**
     * @param levels уровни опыта или {@code null}
     * @param points очки опыта или {@code null}
     * @param items  формулы предметов (могут быть пустыми)
     * @param money  денежная формула или {@code null}
     */
    public static PriceFormula of(CostFormula levels, CostFormula points, Map<Material, CostFormula> items,
                                  CostFormula money) {
        return new PriceFormula(levels, points, items, money);
    }

    public boolean usesMoney() {
        return money != null;
    }

    /**
     * @throws ArithmeticException если значение не помещается в {@code int}
     */
    public MixPrice priceFor(int effectCount) {
        Map<Material, Integer> amounts = new EnumMap<>(Material.class);
        for (Map.Entry<Material, CostFormula> entry : items.entrySet()) {
            int amount = Math.toIntExact(entry.getValue().wholeAmountFor(effectCount));
            if (amount > 0) {
                amounts.put(entry.getKey(), amount);
            }
        }
        return MixPrice.of(
                levels == null ? 0 : Math.toIntExact(levels.wholeAmountFor(effectCount)),
                points == null ? 0 : Math.toIntExact(points.wholeAmountFor(effectCount)),
                amounts,
                money == null ? java.math.BigDecimal.ZERO : money.amountFor(effectCount));
    }

    private static CostFormula requireWhole(CostFormula formula, String name) {
        if (formula != null && !formula.integral()) {
            throw new IllegalArgumentException(name + " cost must be whole");
        }
        return formula;
    }
}
