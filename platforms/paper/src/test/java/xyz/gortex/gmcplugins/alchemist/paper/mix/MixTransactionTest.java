// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixFailEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixPrepareEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixSuccessEvent;
import xyz.gortex.gmcplugins.alchemist.common.CostFormula;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.Fakes;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;
import xyz.gortex.gmcplugins.alchemist.paper.potion.TestPotionItems;

class MixTransactionTest {
    private static final BukkitPotionItems ITEMS = TestPotionItems.create();
    private static final Function<PotionSnapshot, ItemStack> RESULTS =
            snapshot -> ITEMS.write(PotionCodec.encodeResult(snapshot));
    private static final PriceFormula THREE_LEVELS = PriceFormula.of(CostFormula.whole(3, 0), null,
            Collections.<Material, CostFormula>emptyMap(), null);

    private final List<Event> events = new ArrayList<>();
    private final List<LogRecord> logs = new ArrayList<>();
    private Logger logger;
    private Fakes.FakePlayer player;

    @BeforeAll
    static void registerEffectTypes() {
        Fakes.registerEffectTypes();
    }

    @BeforeEach
    void setUp() {
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                logs.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        player = new Fakes.FakePlayer();
        player.level = 10;
    }

    private static RawPotion base(String type) {
        return new RawPotion("POTION", type, false, false, Collections.<RawPotion.RawEffect>emptyList(), null, null);
    }

    private MixSelection put(int slot, RawPotion potion, int amount) {
        ItemStack item = ITEMS.write(potion);
        item.setAmount(amount);
        player.inventory.slots[slot] = item;
        return new MixSelection(slot, potion, amount);
    }

    private MixTransaction.Context context(PriceFormula price, boolean bypass, MoneyProvider money,
                                           Consumer<Event> extra) {
        return new MixTransaction.Context(MixRules.cautiousDefaults(), price, bypass, money, ITEMS, RESULTS,
                event -> {
                    events.add(event);
                    extra.accept(event);
                }, logger);
    }

    private MixTransaction.Context context(PriceFormula price) {
        return context(price, false, null, event -> { });
    }

    private MixResult mix(MixSelection first, MixSelection second, MixTransaction.Context context) {
        return new MixTransaction(player.proxy, first, second, context).execute();
    }

    private void assertFailed(MixResult result, MixFailReason reason) {
        assertFalse(result.succeeded());
        assertEquals(reason, result.reason().get());
        assertFalse(result.result().isPresent());
        assertFalse(result.charged().isPresent());
        Event last = events.get(events.size() - 1);
        assertEquals(reason, ((AlchemistMixFailEvent) last).getReason());
    }

    @Test
    void depositedPotionsUsePlayerOutputAndRequireTheQuotedPrice() {
        Fakes.Inventory basket = new Fakes.Inventory();
        RawPotion speed = base("SPEED");
        RawPotion strength = base("STRENGTH");
        basket.slots[2] = ITEMS.write(speed);
        basket.slots[4] = ITEMS.write(strength);
        MixSelection first = new MixSelection(2, speed, 1);
        MixSelection second = new MixSelection(4, strength, 1);
        MixTransaction.Context context = context(THREE_LEVELS);
        MixResult rejected = new MixTransaction(player.proxy, first, second, context, basket.proxy,
                () -> true, price -> price.isFree()).execute();
        assertFailed(rejected, MixFailReason.CANCELLED);
        assertEquals(10, player.level);
        assertEquals(speed, ITEMS.read(basket.slots[2]).get());
        assertEquals(strength, ITEMS.read(basket.slots[4]).get());
        MixResult accepted = new MixTransaction(player.proxy, first, second, context, basket.proxy,
                () -> true, price -> price.getExperienceLevels() == 3).execute();
        assertTrue(accepted.succeeded());
        assertEquals(7, player.level);
        assertNull(basket.slots[2]);
        assertNull(basket.slots[4]);
        assertSame(accepted.result().get(), player.inventory.slots[0]);
    }

    @Test
    void callbackReplacingDepositCannotChargeOrConsumeReplacement() {
        Fakes.Inventory basket = new Fakes.Inventory();
        RawPotion speed = base("SPEED");
        RawPotion strength = base("STRENGTH");
        basket.slots[2] = ITEMS.write(speed);
        basket.slots[4] = ITEMS.write(strength);
        MixTransaction.Context context = context(THREE_LEVELS, false, null, event -> {
            if (event instanceof AlchemistMixPrepareEvent) {
                basket.slots[2] = ITEMS.write(base("WATER"));
            }
        });
        MixResult result = new MixTransaction(player.proxy, new MixSelection(2, speed, 1),
                new MixSelection(4, strength, 1), context, basket.proxy, () -> true, price -> true).execute();
        assertFailed(result, MixFailReason.INPUT_CHANGED);
        assertEquals(10, player.level);
        assertEquals(base("WATER"), ITEMS.read(basket.slots[2]).get());
        assertEquals(strength, ITEMS.read(basket.slots[4]).get());
        assertNull(player.inventory.slots[0]);
    }

    @Test
    void mixesPaysAndPlacesResultIntoFirstSlot() {
        MixSelection first = put(3, base("SPEED"), 1);
        MixSelection second = put(7, base("STRENGTH"), 1);
        MixResult result = mix(first, second, context(THREE_LEVELS));
        assertTrue(result.succeeded());
        assertEquals(7, player.level);
        assertSame(result.result().get(), player.inventory.slots[3]);
        assertNull(player.inventory.slots[7]);
        RawPotion placed = ITEMS.read(player.inventory.slots[3]).get();
        assertEquals(Integer.valueOf(1), placed.markerVersion());
        assertEquals(2, placed.customEffects().size());
        assertEquals(3, result.charged().get().getExperienceLevels());
        assertTrue(result.effects().isEmpty());
        assertEquals(2, events.size());
        assertTrue(events.get(0) instanceof AlchemistMixPrepareEvent);
        AlchemistMixSuccessEvent success = (AlchemistMixSuccessEvent) events.get(1);
        assertEquals(3, success.getCharged().getExperienceLevels());
    }

    @Test
    void offHandAndStacksUseFreeSlot() {
        MixSelection first = put(MixSelection.OFF_HAND_SLOT, base("SPEED"), 2);
        MixSelection second = put(0, base("STRENGTH"), 3);
        MixResult result = mix(first, second, context(PriceFormula.FREE));
        assertTrue(result.succeeded());
        assertEquals(1, player.inventory.slots[40].getAmount());
        assertEquals(2, player.inventory.slots[0].getAmount());
        assertSame(result.result().get(), player.inventory.slots[1]);
        assertEquals(10, player.level);
    }

    @Test
    void secondSlotIsUsedWhenOnlyItFreesUp() {
        MixSelection first = put(0, base("SPEED"), 2);
        MixSelection second = put(1, base("STRENGTH"), 1);
        assertTrue(mix(first, second, context(PriceFormula.FREE)).succeeded());
        assertEquals(1, player.inventory.slots[0].getAmount());
        assertEquals(Integer.valueOf(1), ITEMS.read(player.inventory.slots[1]).get().markerVersion());
    }

    @Test
    void noSpaceForStackedInputs() {
        MixSelection first = put(0, base("SPEED"), 2);
        MixSelection second = put(1, base("STRENGTH"), 2);
        for (int i = 2; i < 36; i++) {
            player.inventory.slots[i] = Fakes.plain(Material.STONE, 64);
        }
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.NO_SPACE);
        assertEquals(10, player.level);
        assertEquals(2, player.inventory.slots[0].getAmount());
    }

    @Test
    void cannotPayLeavesEverythingUntouched() {
        player.level = 2;
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        ItemStack before = player.inventory.slots[0];
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.CANNOT_PAY);
        assertSame(before, player.inventory.slots[0]);
        assertEquals(2, player.level);
    }

    @Test
    void bypassMakesMixFree() {
        player.level = 0;
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        MixResult result = mix(first, second, context(THREE_LEVELS, true, null, event -> { }));
        assertTrue(result.succeeded());
        assertTrue(result.charged().get().isFree());
    }

    @Test
    void changedOrMissingInputIsRejected() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        put(1, base("REGEN"), 1);
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.INPUT_CHANGED);
        player.inventory.slots[1] = null;
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.INPUT_CHANGED);
        put(1, base("STRENGTH"), 2);
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.INPUT_CHANGED);
        player.inventory.slots[1] = Fakes.plain(Material.STONE, 1);
        assertFailed(mix(first, new MixSelection(1, base("STRENGTH"), 1), context(THREE_LEVELS)),
                MixFailReason.INPUT_CHANGED);
        assertEquals(10, player.level);
    }

    @Test
    void undecodableSnapshotIsRejected() {
        RawPotion unknown = base("FUTURE_POTION");
        player.inventory.slots[0] = ITEMS.write(base("SPEED"));
        player.inventory.slots[1] = ITEMS.write(base("STRENGTH"));
        // Снимок выбора не совпадает с предметом — это тоже изменение входа.
        assertFailed(mix(new MixSelection(0, unknown, 1), new MixSelection(1, base("STRENGTH"), 1),
                context(PriceFormula.FREE)), MixFailReason.INPUT_CHANGED);
    }

    @Test
    void ruleRejectionKeepsEffects() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("POISON"), 1);
        MixResult result = mix(first, second, context(THREE_LEVELS));
        assertFailed(result, MixFailReason.BLOCKED_EFFECT);
        assertEquals(Collections.singletonList(EffectKey.minecraft("poison")), result.effects());
    }

    @Test
    void prepareEventCanCancelOrChangePrice() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        assertFailed(mix(first, second, context(THREE_LEVELS, false, null, event -> {
            if (event instanceof AlchemistMixPrepareEvent) {
                ((AlchemistMixPrepareEvent) event).setCancelled(true);
            }
        })), MixFailReason.CANCELLED);
        MixResult free = mix(first, second, context(THREE_LEVELS, false, null, event -> {
            if (event instanceof AlchemistMixPrepareEvent) {
                ((AlchemistMixPrepareEvent) event).setPrice(MixPrice.FREE);
            }
        }));
        assertTrue(free.succeeded());
        assertEquals(10, player.level);
    }

    @Test
    void quoteCallbackClosingMenuStopsBeforeEconomyCheck() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        AtomicBoolean active = new AtomicBoolean(true);
        Money money = new Money();
        PriceFormula price = PriceFormula.of(null, null, Collections.<Material, CostFormula>emptyMap(),
                CostFormula.money(BigDecimal.ONE, BigDecimal.ZERO));
        MixTransaction.Context context = context(price, false, money, event -> { });

        MixResult result = new MixTransaction(player.proxy, first, second, context, player.inventory.proxy,
                active::get, quote -> {
                    active.set(false);
                    return true;
                }).execute();

        assertFailed(result, MixFailReason.CANCELLED);
        assertEquals(0, money.checks);
        assertEquals(0, money.withdrawals);
        assertEquals(base("SPEED"), ITEMS.read(player.inventory.slots[0]).get());
    }

    @Test
    void economyCheckChangingInputStopsBeforeAnyWithdrawal() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        Money money = new Money();
        money.afterCheck = () -> player.inventory.slots[0] = ITEMS.write(base("WATER"));
        PriceFormula price = PriceFormula.of(CostFormula.whole(2, 0), null,
                Collections.<Material, CostFormula>emptyMap(), CostFormula.money(BigDecimal.ONE, BigDecimal.ZERO));

        assertFailed(mix(first, second, context(price, false, money, event -> { })), MixFailReason.INPUT_CHANGED);
        assertEquals(1, money.checks);
        assertEquals(0, money.withdrawals);
        assertEquals(10, player.level);
        assertEquals(base("WATER"), ITEMS.read(player.inventory.slots[0]).get());
    }

    @Test
    void moneyWithoutEconomyIsUnavailable() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        PriceFormula money = PriceFormula.of(null, null, Collections.<Material, CostFormula>emptyMap(),
                CostFormula.money(BigDecimal.TEN, BigDecimal.ZERO));
        assertFailed(mix(first, second, context(money)), MixFailReason.ECONOMY_UNAVAILABLE);
    }

    @Test
    void failedWithdrawRefundsEarlierSources() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        Money money = new Money();
        money.failWithdraw = true;
        PriceFormula price = PriceFormula.of(CostFormula.whole(2, 0), null,
                Collections.<Material, CostFormula>emptyMap(), CostFormula.money(BigDecimal.ONE, BigDecimal.ZERO));
        assertFailed(mix(first, second, context(price, false, money, event -> { })), MixFailReason.PAYMENT_FAILED);
        assertEquals(10, player.level);
        assertEquals(new BigDecimal("50"), money.balance);
    }

    @Test
    void insufficientMoneyIsCannotPay() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        Money money = new Money();
        PriceFormula price = PriceFormula.of(null, null, Collections.<Material, CostFormula>emptyMap(),
                CostFormula.money(new BigDecimal("60"), BigDecimal.ZERO));
        MixResult result = mix(first, second, context(price, false, money, event -> { }));
        assertFailed(result, MixFailReason.CANNOT_PAY);
        assertEquals(new BigDecimal("50"), money.balance);
    }

    @Test
    void failureAfterPaymentRollsBackItemsAndCost() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        ItemStack firstItem = player.inventory.slots[0];
        ItemStack secondItem = player.inventory.slots[1];
        player.inventory.failOnSetItem = 3;
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.INTERNAL_ERROR);
        assertSame(firstItem, player.inventory.slots[0]);
        assertSame(secondItem, player.inventory.slots[1]);
        assertEquals(1, firstItem.getAmount());
        assertEquals(10, player.level);
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("rolling back")));
    }

    @Test
    void failureRestoringOneSlotStillRestoresTheOtherAndRefundsPayment() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        ItemStack unaffected = player.inventory.slots[1];
        player.inventory.failOnSetItem = 3;
        player.inventory.failOnExtraSetItem = 4;
        assertFailed(mix(first, second, context(THREE_LEVELS)), MixFailReason.INTERNAL_ERROR);
        assertSame(unaffected, player.inventory.slots[1]);
        assertEquals(10, player.level);
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("восстановить слот 0")));
    }

    @Test
    void failureWithStackClearsExtraTargetSlot() {
        MixSelection first = put(0, base("SPEED"), 2);
        MixSelection second = put(1, base("STRENGTH"), 2);
        player.inventory.failOnSetItem = 3;
        assertFailed(mix(first, second, context(PriceFormula.FREE)), MixFailReason.INTERNAL_ERROR);
        assertEquals(2, player.inventory.slots[0].getAmount());
        assertEquals(2, player.inventory.slots[1].getAmount());
        assertNull(player.inventory.slots[2]);
    }

    @Test
    void lostRefundIsLoggedWithPlayerAndAmount() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        Money money = new Money();
        money.failDeposit = true;
        PriceFormula price = PriceFormula.of(null, null, Collections.<Material, CostFormula>emptyMap(),
                CostFormula.money(new BigDecimal("7.5"), BigDecimal.ZERO));
        player.inventory.failOnSetItem = 1;
        assertFailed(mix(first, second, context(price, false, money, event -> { })), MixFailReason.INTERNAL_ERROR);
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("refund failed for Alchemist ("
                + player.id + "): [money=7.5 via test]")));
    }

    @Test
    void resultFactoryFailureIsInternalError() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        MixTransaction.Context broken = new MixTransaction.Context(MixRules.cautiousDefaults(), THREE_LEVELS, false,
                null, ITEMS, snapshot -> {
                    throw new IllegalStateException("no locale");
                }, events::add, logger);
        assertFailed(mix(first, second, broken), MixFailReason.INTERNAL_ERROR);
        assertEquals(10, player.level);
    }

    @Test
    void transactionIsSingleUseAndNeedsTwoSlots() {
        MixSelection first = put(0, base("SPEED"), 1);
        MixSelection second = put(1, base("STRENGTH"), 1);
        MixTransaction transaction = new MixTransaction(player.proxy, first, second, context(PriceFormula.FREE));
        transaction.execute();
        assertThrows(IllegalStateException.class, transaction::execute);
        assertThrows(IllegalArgumentException.class,
                () -> new MixTransaction(player.proxy, first, first, context(PriceFormula.FREE)));
        assertThrows(IllegalArgumentException.class, () -> new MixSelection(36, base("SPEED"), 1));
        assertThrows(IllegalArgumentException.class, () -> new MixSelection(-1, base("SPEED"), 1));
        assertThrows(IllegalArgumentException.class, () -> new MixSelection(0, base("SPEED"), 0));
        assertTrue(MixSelection.validSlot(40));
        assertEquals(0, first.slot());
    }

    /** Счёт 50 с управляемыми отказами. */
    static final class Money implements MoneyProvider {
        BigDecimal balance = new BigDecimal("50");
        boolean failWithdraw;
        boolean failDeposit;
        int checks;
        int withdrawals;
        Runnable afterCheck = () -> { };

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public boolean has(org.bukkit.entity.Player player, BigDecimal amount) {
            checks++;
            afterCheck.run();
            return balance.compareTo(amount) >= 0;
        }

        @Override
        public boolean withdraw(org.bukkit.entity.Player player, BigDecimal amount) {
            withdrawals++;
            if (failWithdraw) {
                return false;
            }
            balance = balance.subtract(amount);
            return true;
        }

        @Override
        public boolean deposit(org.bukkit.entity.Player player, BigDecimal amount) {
            if (failDeposit) {
                return false;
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
