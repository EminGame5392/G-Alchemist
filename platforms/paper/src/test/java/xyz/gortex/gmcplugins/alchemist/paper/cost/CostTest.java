// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.CostFormula;
import xyz.gortex.gmcplugins.alchemist.paper.Fakes;

class CostTest {

    @Test
    void experienceMathMatchesVanilla() {
        assertEquals(7, ExperienceMath.pointsToNext(0));
        assertEquals(37, ExperienceMath.pointsToNext(15));
        assertEquals(42, ExperienceMath.pointsToNext(16));
        assertEquals(112, ExperienceMath.pointsToNext(30));
        assertEquals(121, ExperienceMath.pointsToNext(31));
        assertEquals(0, ExperienceMath.pointsAtLevel(0));
        assertEquals(352, ExperienceMath.pointsAtLevel(16));
        assertEquals(1395, ExperienceMath.pointsAtLevel(30));
        assertEquals(1507, ExperienceMath.pointsAtLevel(31));
        assertEquals(1628, ExperienceMath.pointsAtLevel(32));
        for (int level = 0; level < 60; level++) {
            assertEquals(ExperienceMath.pointsAtLevel(level + 1),
                    ExperienceMath.pointsAtLevel(level) + ExperienceMath.pointsToNext(level), "level " + level);
        }
        assertEquals(352 + 21, ExperienceMath.totalPoints(16, 0.5f));
        assertEquals(ExperienceMath.pointsAtLevel(3), ExperienceMath.totalPoints(2, 7f));
        assertEquals(0, ExperienceMath.totalPoints(0, -1f));
    }

    @Test
    void pointsRoundTrip() {
        for (long points : new long[] {0, 1, 6, 7, 351, 352, 1000, 1507, 5000}) {
            ExperienceMath.State state = ExperienceMath.fromPoints(points);
            assertEquals(points, ExperienceMath.totalPoints(state.level(), state.exp()), "points " + points);
        }
        assertThrows(IllegalArgumentException.class, () -> ExperienceMath.fromPoints(-1));
    }

    @Test
    void levelCost() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        player.level = 5;
        player.exp = 0.25f;
        LevelCost cost = new LevelCost(3);
        assertTrue(cost.canPay(player.proxy));
        assertTrue(cost.charge(player.proxy));
        assertEquals(2, player.level);
        assertEquals(0.25f, player.exp);
        assertFalse(cost.charge(player.proxy));
        assertTrue(cost.refund(player.proxy));
        assertEquals(5, player.level);
        assertEquals("experience-levels=3", cost.describe());
        assertThrows(IllegalArgumentException.class, () -> new LevelCost(0));
    }

    @Test
    void pointCost() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        player.level = 2;
        PointCost cost = new PointCost(10);
        assertTrue(cost.canPay(player.proxy));
        assertTrue(cost.charge(player.proxy));
        assertEquals(6, ExperienceMath.totalPoints(player.level, player.exp));
        assertFalse(cost.charge(player.proxy));
        assertTrue(cost.refund(player.proxy));
        assertEquals(16, ExperienceMath.totalPoints(player.level, player.exp));
        assertEquals("experience-points=10", cost.describe());
        assertThrows(IllegalArgumentException.class, () -> new PointCost(0));
    }

    @Test
    void itemCostCountsOnlyPlainItems() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        ItemStack[] slots = player.inventory.slots;
        slots[0] = Fakes.plain(Material.GLOWSTONE_DUST, 3);
        slots[1] = new Fakes.FakeItem(Material.GLOWSTONE_DUST);
        slots[1].setAmount(64);
        slots[2] = Fakes.plain(Material.GLOWSTONE_DUST, 4);
        slots[40] = Fakes.plain(Material.GLOWSTONE_DUST, 64);
        ItemCost cost = new ItemCost(Collections.singletonMap(Material.GLOWSTONE_DUST, 5));
        assertTrue(cost.canPay(player.proxy));
        assertTrue(cost.charge(player.proxy));
        assertNull(slots[0]);
        assertEquals(64, slots[1].getAmount());
        assertEquals(2, slots[2].getAmount());
        assertEquals(64, slots[40].getAmount());
        assertFalse(new ItemCost(Collections.singletonMap(Material.GLOWSTONE_DUST, 3)).canPay(player.proxy));
        assertFalse(new ItemCost(Collections.singletonMap(Material.GLOWSTONE_DUST, 3)).charge(player.proxy));
        assertTrue(cost.refund(player.proxy));
        assertEquals(Material.GLOWSTONE_DUST, slots[0].getType());
        assertEquals(3, slots[0].getAmount());
        assertEquals(4, slots[2].getAmount());
        assertTrue(cost.describe().startsWith("items="));
        assertThrows(IllegalArgumentException.class,
                () -> new ItemCost(Collections.<Material, Integer>emptyMap()));
    }

    @Test
    void partialItemChargeIsRefundedWhenTheNextSlotFails() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        ItemStack[] slots = player.inventory.slots;
        slots[0] = Fakes.plain(Material.REDSTONE, 2);
        slots[1] = Fakes.plain(Material.REDSTONE, 4);
        player.level = 8;
        player.inventory.failOnSetItem = 2;
        MixPrice price = MixPrice.of(3, 0, Collections.singletonMap(Material.REDSTONE, 4), BigDecimal.ZERO);
        Payment payment = Payment.plan(price, null).payment().get();
        assertEquals(MixFailReason.PAYMENT_FAILED, payment.charge(player.proxy).get());
        assertEquals(4, slots[1].getAmount());
        assertTrue(payment.refund(player.proxy).isEmpty());
        assertEquals(2, slots[0].getAmount());
        assertEquals(8, player.level);
    }

    @Test
    void itemRefundFallsBackToFreeSlot() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        ItemStack[] slots = player.inventory.slots;
        slots[0] = Fakes.plain(Material.REDSTONE, 2);
        ItemCost cost = new ItemCost(Collections.singletonMap(Material.REDSTONE, 2));
        assertTrue(cost.charge(player.proxy));
        slots[0] = Fakes.plain(Material.STONE, 1);
        assertTrue(cost.refund(player.proxy));
        assertEquals(Material.REDSTONE, slots[1].getType());
        slots[0] = Fakes.plain(Material.REDSTONE, 63);
        slots[1] = null;
        ItemCost one = new ItemCost(Collections.singletonMap(Material.REDSTONE, 1));
        assertTrue(one.charge(player.proxy));
        assertEquals(62, slots[0].getAmount());
        assertTrue(one.refund(player.proxy));
        assertEquals(63, slots[0].getAmount());
    }

    @Test
    void itemRefundReportsFullInventory() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        ItemStack[] slots = player.inventory.slots;
        slots[0] = Fakes.plain(Material.REDSTONE, 1);
        ItemCost cost = new ItemCost(Collections.singletonMap(Material.REDSTONE, 1));
        assertTrue(cost.charge(player.proxy));
        for (int i = 0; i < 36; i++) {
            slots[i] = Fakes.plain(Material.STONE, 64);
        }
        assertFalse(cost.refund(player.proxy));
    }

    @Test
    void moneyCostDelegates() {
        RecordingMoney money = new RecordingMoney();
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        MoneyCost cost = new MoneyCost(new BigDecimal("12.5"), money);
        assertTrue(cost.canPay(player.proxy));
        assertTrue(cost.charge(player.proxy));
        assertEquals(new BigDecimal("87.5"), money.balance);
        assertTrue(cost.refund(player.proxy));
        assertEquals(new BigDecimal("100.0"), money.balance);
        assertEquals(new BigDecimal("12.5"), cost.amount());
        assertEquals("money=12.5 via test", cost.describe());
        assertThrows(IllegalArgumentException.class, () -> new MoneyCost(BigDecimal.ZERO, money));
    }

    @Test
    void paymentPlansAndRollsBack() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        player.level = 4;
        player.inventory.slots[0] = Fakes.plain(Material.REDSTONE, 1);
        Map<Material, Integer> items = Collections.singletonMap(Material.REDSTONE, 2);
        MixPrice price = MixPrice.of(2, 1, items, BigDecimal.ONE);
        assertEquals(MixFailReason.ECONOMY_UNAVAILABLE, Payment.plan(price, null).failure().get());
        RecordingMoney money = new RecordingMoney();
        money.available = false;
        assertFalse(Payment.plan(price, money).payment().isPresent());
        money.available = true;
        Payment payment = Payment.plan(price, money).payment().get();
        assertEquals(4, payment.sources().size());
        assertFalse(payment.canPay(player.proxy));
        player.inventory.slots[1] = Fakes.plain(Material.REDSTONE, 1);
        assertTrue(payment.canPay(player.proxy));
        assertFalse(payment.charge(player.proxy).isPresent());
        assertEquals(new BigDecimal("99"), money.balance);
        assertTrue(payment.refund(player.proxy).isEmpty());
        assertEquals(new BigDecimal("100"), money.balance);
        assertEquals(4, player.level);
        assertTrue(Payment.plan(MixPrice.FREE, null).payment().get().sources().isEmpty());
    }

    @Test
    void paymentStopsAtFailedSourceAndReportsLostRefund() {
        Fakes.FakePlayer player = new Fakes.FakePlayer();
        player.level = 10;
        RecordingMoney money = new RecordingMoney();
        Payment payment = Payment.plan(MixPrice.of(3, 0, Collections.<Material, Integer>emptyMap(),
                BigDecimal.TEN), money).payment().get();
        money.failWithdraw = true;
        assertEquals(MixFailReason.PAYMENT_FAILED, payment.charge(player.proxy).get());
        assertEquals(10, player.level);
        money.failWithdraw = false;
        money.throwOnDeposit = true;
        assertFalse(payment.charge(player.proxy).isPresent());
        assertEquals(7, player.level);
        assertEquals(Collections.singletonList("money=10 via test"), payment.refund(player.proxy));
        assertEquals(10, player.level);
        money.throwOnWithdraw = true;
        assertEquals(MixFailReason.PAYMENT_FAILED, payment.charge(player.proxy).get());
    }

    @Test
    void priceFormula() {
        Map<Material, CostFormula> items = new EnumMap<>(Material.class);
        items.put(Material.GLOWSTONE_DUST, CostFormula.whole(1, 1));
        items.put(Material.REDSTONE, CostFormula.whole(0, 0));
        PriceFormula formula = PriceFormula.of(CostFormula.whole(2, 1), null, items,
                CostFormula.money(new BigDecimal("100"), new BigDecimal("50")));
        MixPrice price = formula.priceFor(2);
        assertEquals(4, price.getExperienceLevels());
        assertEquals(0, price.getExperiencePoints());
        assertEquals(Collections.singletonMap(Material.GLOWSTONE_DUST, 3), price.getItems());
        assertEquals(0, new BigDecimal("200").compareTo(price.getMoney()));
        assertTrue(formula.usesMoney());
        assertTrue(PriceFormula.FREE.priceFor(5).isFree());
        assertFalse(PriceFormula.FREE.usesMoney());
        assertEquals(7, PriceFormula.of(null, CostFormula.whole(7, 0), Collections.<Material, CostFormula>emptyMap(),
                null).priceFor(1).getExperiencePoints());
        assertThrows(IllegalArgumentException.class, () -> PriceFormula.of(
                CostFormula.money(BigDecimal.ONE, BigDecimal.ZERO), null,
                Collections.<Material, CostFormula>emptyMap(), null));
        assertThrows(ArithmeticException.class, () -> PriceFormula.of(CostFormula.whole(Integer.MAX_VALUE, 1), null,
                Collections.<Material, CostFormula>emptyMap(), null).priceFor(1));
    }

    /** Счёт в памяти со стартовым балансом 100. */
    static final class RecordingMoney implements MoneyProvider {
        BigDecimal balance = new BigDecimal("100");
        boolean available = true;
        boolean failWithdraw;
        boolean throwOnWithdraw;
        boolean throwOnDeposit;

        @Override
        public boolean available() {
            return available;
        }

        @Override
        public boolean has(org.bukkit.entity.Player player, BigDecimal amount) {
            return balance.compareTo(amount) >= 0;
        }

        @Override
        public boolean withdraw(org.bukkit.entity.Player player, BigDecimal amount) {
            if (throwOnWithdraw) {
                throw new IllegalStateException("economy down");
            }
            if (failWithdraw) {
                return false;
            }
            balance = balance.subtract(amount);
            return true;
        }

        @Override
        public boolean deposit(org.bukkit.entity.Player player, BigDecimal amount) {
            if (throwOnDeposit) {
                throw new IllegalStateException("economy down");
            }
            balance = balance.add(amount);
            return true;
        }

        @Override
        public String name() {
            return "test";
        }
    }
}
