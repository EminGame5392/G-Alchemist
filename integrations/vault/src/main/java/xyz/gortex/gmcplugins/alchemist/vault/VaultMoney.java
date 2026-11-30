// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.vault;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;

/**
 * {@link MoneyProvider} поверх Vault Economy. Провайдер экономики ищется при каждом обращении,
 * поэтому экономика, зарегистрированная позже G-Alchemist, подхватывается без перезапуска.
 * Все вызовы — в главном потоке. Исключение провайдера считается отказом операции.
 */
public final class VaultMoney implements MoneyProvider {
    static final String VAULT_PLUGIN = "Vault";

    private final Supplier<Optional<EconomyBridge>> economy;
    private final Logger logger;

    VaultMoney(Supplier<Optional<EconomyBridge>> economy, Logger logger) {
        this.economy = Objects.requireNonNull(economy, "economy");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Провайдер денег сервера; без плагина Vault классы Vault не загружаются. */
    public static VaultMoney forServer(Server server, Logger logger) {
        Objects.requireNonNull(server, "server");
        return new VaultMoney(() -> lookup(server), logger);
    }

    static Optional<EconomyBridge> lookup(Server server) {
        if (server.getPluginManager().getPlugin(VAULT_PLUGIN) == null) {
            return Optional.empty();
        }
        return VaultEconomyBridge.lookup(server);
    }

    @Override
    public boolean available() {
        return enabled().isPresent();
    }

    @Override
    public boolean has(Player player, BigDecimal amount) {
        Optional<EconomyBridge> bridge = enabled();
        if (!bridge.isPresent() || !valid(amount)) {
            return false;
        }
        try {
            return bridge.get().has(player, amount.doubleValue());
        } catch (RuntimeException failure) {
            logger.log(Level.WARNING, "G-Alchemist: economy balance check failed", failure);
            return false;
        }
    }

    @Override
    public boolean withdraw(Player player, BigDecimal amount) {
        Optional<EconomyBridge> bridge = enabled();
        if (!bridge.isPresent() || !valid(amount)) {
            return false;
        }
        try {
            return bridge.get().withdraw(player, amount.doubleValue());
        } catch (RuntimeException failure) {
            logger.log(Level.WARNING, "G-Alchemist: economy withdraw failed", failure);
            return false;
        }
    }

    @Override
    public boolean deposit(Player player, BigDecimal amount) {
        Optional<EconomyBridge> bridge = enabled();
        if (!bridge.isPresent() || !valid(amount)) {
            return false;
        }
        try {
            return bridge.get().deposit(player, amount.doubleValue());
        } catch (RuntimeException failure) {
            logger.log(Level.WARNING, "G-Alchemist: economy deposit failed", failure);
            return false;
        }
    }

    @Override
    public String name() {
        Optional<EconomyBridge> bridge = resolve();
        if (!bridge.isPresent()) {
            return "vault (no economy)";
        }
        try {
            return "vault:" + bridge.get().name();
        } catch (RuntimeException failure) {
            return "vault (unknown economy)";
        }
    }

    private Optional<EconomyBridge> enabled() {
        Optional<EconomyBridge> bridge = resolve();
        try {
            return bridge.isPresent() && bridge.get().isEnabled() ? bridge : Optional.<EconomyBridge>empty();
        } catch (RuntimeException failure) {
            logger.log(Level.WARNING, "G-Alchemist: economy state check failed", failure);
            return Optional.empty();
        }
    }

    private Optional<EconomyBridge> resolve() {
        try {
            Optional<EconomyBridge> bridge = economy.get();
            return bridge == null ? Optional.<EconomyBridge>empty() : bridge;
        } catch (RuntimeException | LinkageError failure) {
            logger.log(Level.WARNING, "G-Alchemist: Vault economy lookup failed", failure);
            return Optional.empty();
        }
    }

    /** Сумма положительна и представима в double без бесконечности. */
    private static boolean valid(BigDecimal amount) {
        return amount != null && amount.signum() > 0 && !Double.isInfinite(amount.doubleValue());
    }
}
