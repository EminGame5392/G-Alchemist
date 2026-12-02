// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.mix;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.PlayerInventory;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixFailEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixPrepareEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixSuccessEvent;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.cost.Payment;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;

/**
 * Смешивание в главном потоке с повторной сверкой сессии и предметов после внешних вызовов.
 * Объект одноразовый: повторный {@link #execute} отклоняется.
 */
public final class MixTransaction {
    private final AtomicBoolean started = new AtomicBoolean();
    private final Player player;
    private final MixSelection first;
    private final MixSelection second;
    private final Context context;
    private final Inventory inputs;
    private final BooleanSupplier active;
    private final Function<MixPrice, Boolean> confirmPrice;

    public MixTransaction(Player player, MixSelection first, MixSelection second, Context context) {
        this(player, first, second, context, player.getInventory(), () -> true, price -> true);
    }

    public MixTransaction(Player player, MixSelection first, MixSelection second, Context context,
                          Inventory inputs, BooleanSupplier active, Function<MixPrice, Boolean> confirmPrice) {
        this.player = Objects.requireNonNull(player, "player");
        this.first = Objects.requireNonNull(first, "first");
        this.second = Objects.requireNonNull(second, "second");
        this.context = Objects.requireNonNull(context, "context");
        this.inputs = Objects.requireNonNull(inputs, "inputs");
        this.active = Objects.requireNonNull(active, "active");
        this.confirmPrice = Objects.requireNonNull(confirmPrice, "confirmPrice");
        if (first.slot() == second.slot()) {
            throw new IllegalArgumentException("the same slot is selected twice: " + first.slot());
        }
    }

    /**
     * @throws IllegalStateException при повторном вызове
     */
    public MixResult execute() {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("mix transaction already executed");
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack firstItem = inputs.getItem(first.slot());
        ItemStack secondItem = inputs.getItem(second.slot());
        if (!active.getAsBoolean() || !unchanged(firstItem, first) || !unchanged(secondItem, second)) {
            return fail(MixFailReason.INPUT_CHANGED);
        }
        Optional<PotionSnapshot> firstPotion = PotionCodec.decode(first.potion());
        Optional<PotionSnapshot> secondPotion = PotionCodec.decode(second.potion());
        if (!firstPotion.isPresent() || !secondPotion.isPresent()) {
            return fail(MixFailReason.INPUT_CHANGED);
        }
        MixOutcome outcome = context.rules.mix(firstPotion.get(), secondPotion.get());
        if (!outcome.isMixed()) {
            return fail(MixFailReason.valueOf(outcome.reason().get().name()), outcome.effects());
        }
        PotionSnapshot mixed = outcome.result().get();
        int target = targetSlot(inventory);
        if (target < 0) {
            return fail(MixFailReason.NO_SPACE);
        }
        ItemStack result;
        try {
            result = context.resultFactory.apply(mixed);
        } catch (RuntimeException failure) {
            context.logger.log(Level.SEVERE, "G-Alchemist: cannot create mixing result", failure);
            return fail(MixFailReason.INTERNAL_ERROR);
        }
        MixPrice price = context.bypassCost ? MixPrice.FREE : context.price.priceFor(mixed.effects().size());
        AlchemistMixPrepareEvent prepare = new AlchemistMixPrepareEvent(player, firstItem, secondItem, result, price);
        context.events.accept(prepare);
        if (prepare.isCancelled() || !active.getAsBoolean()) {
            return fail(MixFailReason.CANCELLED);
        }
        price = prepare.getPrice();
        if (!confirmPrice.apply(price) || !active.getAsBoolean()) {
            return fail(MixFailReason.CANCELLED);
        }
        if (!unchanged(inputs.getItem(first.slot()), first) || !unchanged(inputs.getItem(second.slot()), second)) {
            return fail(MixFailReason.INPUT_CHANGED);
        }
        target = targetSlot(inventory);
        if (target < 0) {
            return fail(MixFailReason.NO_SPACE);
        }
        Payment payment;
        try {
            Payment.Plan plan = Payment.plan(price, context.money);
            if (plan.failure().isPresent()) {
                return fail(plan.failure().get());
            }
            payment = plan.payment().get();
            if (!payment.canPay(player)) {
                return fail(MixFailReason.CANNOT_PAY);
            }
        } catch (RuntimeException failure) {
            context.logger.log(Level.WARNING, "G-Alchemist: проверка оплаты недоступна", failure);
            return fail(MixFailReason.PAYMENT_FAILED);
        }
        if (!active.getAsBoolean()) {
            return fail(MixFailReason.CANCELLED);
        }
        if (!unchanged(inputs.getItem(first.slot()), first) || !unchanged(inputs.getItem(second.slot()), second)) {
            return fail(MixFailReason.INPUT_CHANGED);
        }
        target = targetSlot(inventory);
        if (target < 0) {
            return fail(MixFailReason.NO_SPACE);
        }
        Optional<MixFailReason> charge = payment.charge(player);
        if (charge.isPresent()) {
            refund(payment);
            return fail(charge.get());
        }
        boolean consumesTarget = inputs == inventory && (target == first.slot() || target == second.slot());
        ItemStack targetItem;
        boolean stillValid;
        try {
            firstItem = inputs.getItem(first.slot());
            secondItem = inputs.getItem(second.slot());
            targetItem = inventory.getItem(target);
            stillValid = active.getAsBoolean() && unchanged(firstItem, first) && unchanged(secondItem, second)
                    && (consumesTarget || targetItem == null || targetItem.getType().isAir());
        } catch (RuntimeException failure) {
            refund(payment);
            context.logger.log(Level.SEVERE, "G-Alchemist: не удалось перепроверить инвентарь", failure);
            return fail(MixFailReason.INTERNAL_ERROR);
        }
        if (!stillValid) {
            refund(payment);
            return fail(MixFailReason.INPUT_CHANGED);
        }
        int firstAmount = firstItem.getAmount();
        int secondAmount = secondItem.getAmount();
        try {
            consume(inputs, first.slot(), firstItem);
            consume(inputs, second.slot(), secondItem);
            inventory.setItem(target, result);
        } catch (RuntimeException failure) {
            context.logger.log(Level.SEVERE, "G-Alchemist: mixing failed after payment, rolling back for "
                    + player.getName(), failure);
            if (!consumesTarget) {
                restore(inventory, target, targetItem, targetItem == null ? 0 : targetItem.getAmount());
            }
            restore(inputs, first.slot(), firstItem, firstAmount);
            restore(inputs, second.slot(), secondItem, secondAmount);
            refund(payment);
            return fail(MixFailReason.INTERNAL_ERROR);
        }
        context.events.accept(new AlchemistMixSuccessEvent(player, result, price));
        return MixResult.success(result, price);
    }

    /** Возврат оплаты; несостоявшийся возврат пишется в журнал ERROR для ручной компенсации (Р13). */
    private void refund(Payment payment) {
        List<String> lost = payment.refund(player);
        if (!lost.isEmpty()) {
            context.logger.severe("G-Alchemist: refund failed for " + player.getName() + " ("
                    + player.getUniqueId() + "): " + lost + "; manual compensation required");
        }
    }

    private boolean unchanged(ItemStack item, MixSelection selection) {
        if (item == null || item.getAmount() != selection.amount()) {
            return false;
        }
        Optional<RawPotion> current = context.items.read(item);
        return current.isPresent() && current.get().equals(selection.potion());
    }

    /** Слот первого входа, если он освободится; иначе второго; иначе первый пустой. */
    private int targetSlot(PlayerInventory inventory) {
        if (inputs != inventory) {
            return inventory.firstEmpty();
        }
        if (first.amount() == 1) {
            return first.slot();
        }
        if (second.amount() == 1) {
            return second.slot();
        }
        return inventory.firstEmpty();
    }

    private static void consume(Inventory inventory, int slot, ItemStack item) {
        if (item.getAmount() == 1) {
            inventory.setItem(slot, null);
        } else {
            item.setAmount(item.getAmount() - 1);
            inventory.setItem(slot, item);
        }
    }

    private void restore(Inventory inventory, int slot, ItemStack item, int amount) {
        try {
            if (item != null) {
                item.setAmount(amount);
            }
            inventory.setItem(slot, item);
        } catch (RuntimeException failure) {
            context.logger.log(Level.SEVERE, "G-Alchemist: не удалось восстановить слот " + slot
                    + " для " + player.getUniqueId() + ". Нужна ручная сверка.", failure);
        }
    }

    private MixResult fail(MixFailReason reason) {
        return fail(reason, Collections.<EffectKey>emptyList());
    }

    private MixResult fail(MixFailReason reason, List<EffectKey> effects) {
        context.events.accept(new AlchemistMixFailEvent(player, reason));
        return MixResult.failure(reason, effects);
    }

    /** Неизменяемые зависимости операции из текущего снимка конфига. */
    public static final class Context {
        private final MixRules rules;
        private final PriceFormula price;
        private final boolean bypassCost;
        private final MoneyProvider money;
        private final BukkitPotionItems items;
        private final Function<PotionSnapshot, ItemStack> resultFactory;
        private final Consumer<Event> events;
        private final Logger logger;

        /**
         * @param money         провайдер денег или {@code null}, если Vault не подключён
         * @param resultFactory создаёт предмет результата с именем и описанием
         * @param events        вызов событий, на сервере — {@code PluginManager::callEvent}
         */
        public Context(MixRules rules, PriceFormula price, boolean bypassCost, MoneyProvider money,
                       BukkitPotionItems items, Function<PotionSnapshot, ItemStack> resultFactory,
                       Consumer<Event> events, Logger logger) {
            this.rules = Objects.requireNonNull(rules, "rules");
            this.price = Objects.requireNonNull(price, "price");
            this.bypassCost = bypassCost;
            this.money = money;
            this.items = Objects.requireNonNull(items, "items");
            this.resultFactory = Objects.requireNonNull(resultFactory, "resultFactory");
            this.events = Objects.requireNonNull(events, "events");
            this.logger = Objects.requireNonNull(logger, "logger");
        }
    }
}
