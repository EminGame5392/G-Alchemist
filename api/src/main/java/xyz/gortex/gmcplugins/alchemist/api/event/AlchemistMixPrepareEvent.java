// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api.event;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;

/**
 * Вызывается в главном потоке после проверки правил и до оплаты. Обработчик может отменить
 * смешивание или изменить цену. Предметы передаются копиями: их изменение не влияет на инвентарь.
 */
public final class AlchemistMixPrepareEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final ItemStack firstInput;
    private final ItemStack secondInput;
    private final ItemStack result;
    private MixPrice price;
    private boolean cancelled;

    public AlchemistMixPrepareEvent(Player player, ItemStack firstInput, ItemStack secondInput, ItemStack result,
                                    MixPrice price) {
        super(Objects.requireNonNull(player, "player"));
        this.firstInput = Objects.requireNonNull(firstInput, "firstInput").clone();
        this.secondInput = Objects.requireNonNull(secondInput, "secondInput").clone();
        this.result = Objects.requireNonNull(result, "result").clone();
        this.price = Objects.requireNonNull(price, "price");
    }

    /** @return копия первого выбранного зелья */
    public ItemStack getFirstInput() {
        return firstInput.clone();
    }

    /** @return копия второго выбранного зелья */
    public ItemStack getSecondInput() {
        return secondInput.clone();
    }

    /** @return копия будущего результата */
    public ItemStack getResult() {
        return result.clone();
    }

    public MixPrice getPrice() {
        return price;
    }

    /** Заменяет цену. {@link MixPrice#FREE} делает смешивание бесплатным. */
    public void setPrice(MixPrice price) {
        this.price = Objects.requireNonNull(price, "price");
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
