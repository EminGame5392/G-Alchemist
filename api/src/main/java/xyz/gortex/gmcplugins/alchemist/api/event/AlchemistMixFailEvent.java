// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.api.event;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;

/** Вызывается в главном потоке, когда подтверждённое смешивание не состоялось. */
public final class AlchemistMixFailEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();

    private final MixFailReason reason;

    public AlchemistMixFailEvent(Player player, MixFailReason reason) {
        super(Objects.requireNonNull(player, "player"));
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public MixFailReason getReason() {
        return reason;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
