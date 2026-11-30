// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.vault;

import org.bukkit.entity.Player;

/**
 * Узкий доступ к экономике без типов Vault. Единственная реализация с классами Vault —
 * {@link VaultEconomyBridge}; остальной код и тесты работают только с этим интерфейсом.
 */
interface EconomyBridge {
    boolean isEnabled();

    String name();

    boolean has(Player player, double amount);

    /** @return {@code true} только если экономика подтвердила успех операции */
    boolean withdraw(Player player, double amount);

    /** @return {@code true} только если экономика подтвердила успех операции */
    boolean deposit(Player player, double amount);
}
