// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.math.BigDecimal;
import java.util.Objects;

/** Цена одного источника: {@code base + perEffect × число эффектов результата} (решение Р12). */
public final class CostFormula {
    public static final CostFormula ZERO = new CostFormula(BigDecimal.ZERO, BigDecimal.ZERO, false);

    private final BigDecimal base;
    private final BigDecimal perEffect;
    private final boolean integral;

    private CostFormula(BigDecimal base, BigDecimal perEffect, boolean integral) {
        this.base = requireNonNegative(base, "base");
        this.perEffect = requireNonNegative(perEffect, "per-effect");
        this.integral = integral;
        if (integral && (!isWhole(base) || !isWhole(perEffect))) {
            throw new IllegalArgumentException("cost must be a whole number: " + base + " + " + perEffect);
        }
    }

    /** Денежная цена, допускает дробную часть. */
    public static CostFormula money(BigDecimal base, BigDecimal perEffect) {
        return new CostFormula(base, perEffect, false);
    }

    /** Цена в целых единицах: уровни, очки опыта, предметы. */
    public static CostFormula whole(long base, long perEffect) {
        return new CostFormula(BigDecimal.valueOf(base), BigDecimal.valueOf(perEffect), true);
    }

    public BigDecimal base() {
        return base;
    }

    public BigDecimal perEffect() {
        return perEffect;
    }

    public boolean integral() {
        return integral;
    }

    public BigDecimal amountFor(int effectCount) {
        if (effectCount < 0) {
            throw new IllegalArgumentException("effect count is negative: " + effectCount);
        }
        return base.add(perEffect.multiply(BigDecimal.valueOf(effectCount)));
    }

    /**
     * @throws ArithmeticException если цена не помещается в {@code long} или формула не целочисленная
     */
    public long wholeAmountFor(int effectCount) {
        if (!integral) {
            throw new ArithmeticException("money formula has no whole amount");
        }
        return amountFor(effectCount).longValueExact();
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String name) {
        Objects.requireNonNull(value, name);
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
        return value;
    }

    private static boolean isWhole(BigDecimal value) {
        return value.signum() == 0 || value.stripTrailingZeros().scale() <= 0;
    }
}
