// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.testeconomy;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import net.milkbowl.vault.economy.AbstractEconomy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Экономика в памяти с переключаемыми сбоями. Банков нет. */
final class TestEconomy extends AbstractEconomy {
    static final double STARTING_BALANCE = 1000.0;

    private final Map<String, Double> balances = new ConcurrentHashMap<>();
    private final Logger logger;
    volatile boolean failWithdraw;
    volatile boolean failDeposit;
    /** После успешного списания денег обнуляет опыт игрока, чтобы следующее списание сорвалось. */
    volatile boolean drainExperience;

    TestEconomy(Logger logger) {
        this.logger = logger;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    double balance(String name) {
        return balances.getOrDefault(key(name), STARTING_BALANCE);
    }

    void set(String name, double amount) {
        balances.put(key(name), amount);
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public String getName() {
        return "G-AlchemistTestEconomy";
    }

    @Override
    public boolean hasBankSupport() {
        return false;
    }

    @Override
    public int fractionalDigits() {
        return 2;
    }

    @Override
    public String format(double amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }

    @Override
    public String currencyNamePlural() {
        return "coins";
    }

    @Override
    public String currencyNameSingular() {
        return "coin";
    }

    @Override
    public boolean hasAccount(String playerName) {
        return true;
    }

    @Override
    public boolean hasAccount(String playerName, String worldName) {
        return true;
    }

    @Override
    public double getBalance(String playerName) {
        return balance(playerName);
    }

    @Override
    public double getBalance(String playerName, String world) {
        return balance(playerName);
    }

    @Override
    public boolean has(String playerName, double amount) {
        return balance(playerName) >= amount;
    }

    @Override
    public boolean has(String playerName, String worldName, double amount) {
        return has(playerName, amount);
    }

    @Override
    public synchronized EconomyResponse withdrawPlayer(String playerName, double amount) {
        double balance = balance(playerName);
        if (failWithdraw) {
            logger.info("[TestEco] withdraw " + amount + " from " + playerName + " -> injected failure");
            return new EconomyResponse(0, balance, ResponseType.FAILURE, "injected withdraw failure");
        }
        if (amount < 0 || balance < amount) {
            return new EconomyResponse(0, balance, ResponseType.FAILURE, "insufficient funds");
        }
        set(playerName, balance - amount);
        logger.info("[TestEco] withdraw " + amount + " from " + playerName + " -> " + (balance - amount));
        if (drainExperience) {
            Player player = Bukkit.getPlayerExact(playerName);
            if (player != null) {
                player.setLevel(0);
                player.setExp(0.0f);
                logger.info("[TestEco] drained experience of " + playerName);
            }
        }
        return new EconomyResponse(amount, balance - amount, ResponseType.SUCCESS, null);
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return withdrawPlayer(playerName, amount);
    }

    @Override
    public synchronized EconomyResponse depositPlayer(String playerName, double amount) {
        double balance = balance(playerName);
        if (failDeposit) {
            logger.info("[TestEco] deposit " + amount + " to " + playerName + " -> injected failure");
            return new EconomyResponse(0, balance, ResponseType.FAILURE, "injected deposit failure");
        }
        if (amount < 0) {
            return new EconomyResponse(0, balance, ResponseType.FAILURE, "negative amount");
        }
        set(playerName, balance + amount);
        logger.info("[TestEco] deposit " + amount + " to " + playerName + " -> " + (balance + amount));
        return new EconomyResponse(amount, balance + amount, ResponseType.SUCCESS, null);
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return depositPlayer(playerName, amount);
    }

    private static EconomyResponse noBanks() {
        return new EconomyResponse(0, 0, ResponseType.NOT_IMPLEMENTED, "no banks");
    }

    @Override
    public EconomyResponse createBank(String name, String player) {
        return noBanks();
    }

    @Override
    public EconomyResponse deleteBank(String name) {
        return noBanks();
    }

    @Override
    public EconomyResponse bankBalance(String name) {
        return noBanks();
    }

    @Override
    public EconomyResponse bankHas(String name, double amount) {
        return noBanks();
    }

    @Override
    public EconomyResponse bankWithdraw(String name, double amount) {
        return noBanks();
    }

    @Override
    public EconomyResponse bankDeposit(String name, double amount) {
        return noBanks();
    }

    @Override
    public EconomyResponse isBankOwner(String name, String playerName) {
        return noBanks();
    }

    @Override
    public EconomyResponse isBankMember(String name, String playerName) {
        return noBanks();
    }

    @Override
    public List<String> getBanks() {
        return Collections.emptyList();
    }

    @Override
    public boolean createPlayerAccount(String playerName) {
        return true;
    }

    @Override
    public boolean createPlayerAccount(String playerName, String worldName) {
        return true;
    }
}
