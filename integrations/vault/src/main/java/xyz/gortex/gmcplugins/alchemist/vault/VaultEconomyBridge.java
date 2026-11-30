// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.vault;

import java.util.Optional;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Единственный класс, который обращается к Vault. Загружается только после того, как
 * {@link VaultMoney} убедился, что плагин Vault установлен. Тестами не исполняется:
 * без сервера классов Vault на classpath тестов нет.
 */
final class VaultEconomyBridge implements EconomyBridge {
    private final Economy economy;

    private VaultEconomyBridge(Economy economy) {
        this.economy = economy;
    }

    static Optional<EconomyBridge> lookup(Server server) {
        RegisteredServiceProvider<Economy> registration =
                server.getServicesManager().getRegistration(Economy.class);
        if (registration == null || registration.getProvider() == null) {
            return Optional.empty();
        }
        return Optional.<EconomyBridge>of(new VaultEconomyBridge(registration.getProvider()));
    }

    @Override
    public boolean isEnabled() {
        return economy.isEnabled();
    }

    @Override
    public String name() {
        return economy.getName();
    }

    @Override
    public boolean has(Player player, double amount) {
        return economy.has(player, amount);
    }

    @Override
    public boolean withdraw(Player player, double amount) {
        return succeeded(economy.withdrawPlayer(player, amount));
    }

    @Override
    public boolean deposit(Player player, double amount) {
        return succeeded(economy.depositPlayer(player, amount));
    }

    private static boolean succeeded(EconomyResponse response) {
        return response != null && response.transactionSuccess();
    }
}
