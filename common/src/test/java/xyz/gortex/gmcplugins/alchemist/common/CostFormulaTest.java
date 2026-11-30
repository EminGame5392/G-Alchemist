// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CostFormulaTest {

    @Test
    void wholeFormula() {
        CostFormula levels = CostFormula.whole(5, 2);
        assertTrue(levels.integral());
        assertEquals(5, levels.wholeAmountFor(0));
        assertEquals(17, levels.wholeAmountFor(6));
        assertEquals(BigDecimal.valueOf(5), levels.base());
        assertEquals(BigDecimal.valueOf(2), levels.perEffect());
    }

    @Test
    void moneyFormula() {
        CostFormula money = CostFormula.money(new BigDecimal("100.50"), new BigDecimal("25"));
        assertFalse(money.integral());
        assertEquals(0, new BigDecimal("150.50").compareTo(money.amountFor(2)));
        assertThrows(ArithmeticException.class, () -> money.wholeAmountFor(1));
    }

    @Test
    void zeroAndValidation() {
        assertEquals(0, CostFormula.ZERO.amountFor(10).signum());
        assertThrows(IllegalArgumentException.class, () -> CostFormula.whole(-1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> CostFormula.money(BigDecimal.ONE, new BigDecimal("-0.01")));
        assertThrows(NullPointerException.class, () -> CostFormula.money(null, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> CostFormula.ZERO.amountFor(-1));
    }

    @Test
    void wholeOverflowIsDetected() {
        assertThrows(ArithmeticException.class,
                () -> CostFormula.whole(Long.MAX_VALUE, 1).wholeAmountFor(1));
    }
}
