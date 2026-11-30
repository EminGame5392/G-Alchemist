// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api.event;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;

/** Вызывается в главном потоке после того, как результат положен в инвентарь и цена списана. */
public final class AlchemistMixSuccessEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();

    private final ItemStack result;
    private final MixPrice charged;

    public AlchemistMixSuccessEvent(Player player, ItemStack result, MixPrice charged) {
        super(Objects.requireNonNull(player, "player"));
        this.result = Objects.requireNonNull(result, "result").clone();
        this.charged = Objects.requireNonNull(charged, "charged");
    }

    /** @return копия выданного результата */
    public ItemStack getResult() {
        return result.clone();
    }

    /** @return фактически списанная цена; {@link MixPrice#FREE} при обходе оплаты */
    public MixPrice getCharged() {
        return charged;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
