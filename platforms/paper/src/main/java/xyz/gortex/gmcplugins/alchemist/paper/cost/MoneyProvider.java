// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.math.BigDecimal;
import org.bukkit.entity.Player;

/**
 * Денежный счёт игрока. Реализация через Vault находится в модуле {@code integrations:vault};
 * этот интерфейс не ссылается на классы Vault. Вызывается в главном потоке.
 */
public interface MoneyProvider {
    /** @return провайдер готов к работе (Vault и economy зарегистрированы) */
    boolean available();

    boolean has(Player player, BigDecimal amount);

    /** @return {@code true} только при подтверждённом успехе списания */
    boolean withdraw(Player player, BigDecimal amount);

    /** @return {@code true} только при подтверждённом успехе зачисления */
    boolean deposit(Player player, BigDecimal amount);

    /** Имя провайдера для журнала. */
    String name();
}
