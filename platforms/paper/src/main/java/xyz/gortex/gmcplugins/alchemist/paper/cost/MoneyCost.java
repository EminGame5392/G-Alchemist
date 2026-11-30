// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.math.BigDecimal;
import java.util.Objects;
import org.bukkit.entity.Player;

/** Списание денег через {@link MoneyProvider}. */
final class MoneyCost implements CostSource {
    private final BigDecimal amount;
    private final MoneyProvider provider;

    MoneyCost(BigDecimal amount, MoneyProvider provider) {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("money must be positive: " + amount);
        }
        this.amount = amount;
        this.provider = Objects.requireNonNull(provider, "provider");
    }

    BigDecimal amount() {
        return amount;
    }

    @Override
    public boolean canPay(Player player) {
        return provider.has(player, amount);
    }

    @Override
    public boolean charge(Player player) {
        return provider.withdraw(player, amount);
    }

    @Override
    public boolean refund(Player player) {
        return provider.deposit(player, amount);
    }

    @Override
    public String describe() {
        return "money=" + amount.toPlainString() + " via " + provider.name();
    }
}
