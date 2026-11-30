// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import org.bukkit.entity.Player;

/**
 * Один источник оплаты. Все методы вызываются в главном потоке в пределах одной операции.
 * {@link #refund} вызывается только после успешного {@link #charge} того же экземпляра.
 */
public interface CostSource {
    boolean canPay(Player player);

    /** @return {@code false}, если источник отказал; тогда ничего не списано */
    boolean charge(Player player);

    /** @return {@code false}, если вернуть списанное не удалось */
    boolean refund(Player player);

    /** Описание для журнала, без персональных данных. */
    String describe();
}
