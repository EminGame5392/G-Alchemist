// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VaultMoneyTest {
    private static final Player PLAYER = (Player) Proxy.newProxyInstance(VaultMoneyTest.class.getClassLoader(),
            new Class<?>[] {Player.class}, (proxy, method, args) -> {
                throw new UnsupportedOperationException(method.getName());
            });

    private final List<LogRecord> logs = new ArrayList<>();
    private Logger logger;
    private FakeEconomy economy;

    @BeforeEach
    void setUp() {
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                logs.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        economy = new FakeEconomy();
    }

    private VaultMoney money() {
        return new VaultMoney(() -> Optional.<EconomyBridge>of(economy), logger);
    }

    @Test
    void vaultClassesAreNotOnTestClasspath() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"));
    }

    @Test
    void withdrawsAndDepositsAsDouble() {
        VaultMoney money = money();
        assertTrue(money.available());
        assertTrue(money.has(PLAYER, new BigDecimal("12.5")));
        assertFalse(money.has(PLAYER, new BigDecimal("100.01")));
        assertTrue(money.withdraw(PLAYER, new BigDecimal("12.5")));
        assertEquals(87.5, economy.balance, 1e-9);
        assertTrue(money.deposit(PLAYER, new BigDecimal("2.5")));
        assertEquals(90.0, economy.balance, 1e-9);
        assertEquals("vault:fake", money.name());
    }

    @Test
    void unsuccessfulResponsesAreFailures() {
        economy.failWithdraw = true;
        economy.failDeposit = true;
        VaultMoney money = money();
        assertFalse(money.withdraw(PLAYER, BigDecimal.ONE));
        assertFalse(money.deposit(PLAYER, BigDecimal.ONE));
        assertEquals(100.0, economy.balance, 1e-9);
    }

    @Test
    void exceptionsAreFailuresAndLogged() {
        economy.explode = true;
        VaultMoney money = money();
        assertFalse(money.has(PLAYER, BigDecimal.ONE));
        assertFalse(money.withdraw(PLAYER, BigDecimal.ONE));
        assertFalse(money.deposit(PLAYER, BigDecimal.ONE));
        assertEquals("vault (unknown economy)", money.name());
        assertEquals(3, logs.size());
    }

    @Test
    void rejectsInvalidAmounts() {
        VaultMoney money = money();
        for (BigDecimal amount : new BigDecimal[] {null, BigDecimal.ZERO, new BigDecimal("-1"),
                new BigDecimal("1e400")}) {
            assertFalse(money.has(PLAYER, amount));
            assertFalse(money.withdraw(PLAYER, amount));
            assertFalse(money.deposit(PLAYER, amount));
        }
        assertEquals(100.0, economy.balance, 1e-9);
        assertEquals(0, economy.calls);
    }

    @Test
    void disabledOrMissingEconomyIsUnavailable() {
        economy.enabled = false;
        VaultMoney money = money();
        assertFalse(money.available());
        assertFalse(money.withdraw(PLAYER, BigDecimal.ONE));
        assertFalse(money.has(PLAYER, BigDecimal.ONE));
        assertFalse(money.deposit(PLAYER, BigDecimal.ONE));
        assertEquals("vault:fake", money.name());

        VaultMoney none = new VaultMoney(Optional::empty, logger);
        assertFalse(none.available());
        assertEquals("vault (no economy)", none.name());
        VaultMoney nullLookup = new VaultMoney(() -> null, logger);
        assertFalse(nullLookup.available());
    }

    @Test
    void lookupFailuresAreUnavailable() {
        VaultMoney broken = new VaultMoney(() -> {
            throw new NoClassDefFoundError("net/milkbowl/vault/economy/Economy");
        }, logger);
        assertFalse(broken.available());
        economy.explodeOnEnabled = true;
        assertFalse(money().available());
        assertEquals(2, logs.size());
    }

    @Test
    void economyRegisteredLaterIsPickedUp() {
        Optional<?>[] current = {Optional.empty()};
        @SuppressWarnings("unchecked")
        VaultMoney money = new VaultMoney(() -> (Optional<EconomyBridge>) current[0], logger);
        assertFalse(money.available());
        current[0] = Optional.of(economy);
        assertTrue(money.available());
    }

    @Test
    void serverWithoutVaultDoesNotTouchVaultClasses() {
        PluginManager plugins = (PluginManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {PluginManager.class}, (proxy, method, args) -> {
                    assertEquals("getPlugin", method.getName());
                    assertEquals(VaultMoney.VAULT_PLUGIN, args[0]);
                    return null;
                });
        Server server = (Server) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Server.class},
                (proxy, method, args) -> {
                    assertEquals("getPluginManager", method.getName());
                    return plugins;
                });
        VaultMoney money = VaultMoney.forServer(server, logger);
        assertFalse(money.available());
        assertFalse(VaultMoney.lookup(server).isPresent());
        assertThrows(NullPointerException.class, () -> VaultMoney.forServer(null, logger));
        assertThrows(NullPointerException.class, () -> new VaultMoney(null, logger));
        assertTrue(logs.isEmpty());
    }

    /** Экономика в памяти: баланс 100 и управляемые отказы. */
    static final class FakeEconomy implements EconomyBridge {
        double balance = 100;
        boolean enabled = true;
        boolean failWithdraw;
        boolean failDeposit;
        boolean explode;
        boolean explodeOnEnabled;
        int calls;

        @Override
        public boolean isEnabled() {
            if (explodeOnEnabled) {
                throw new IllegalStateException("state");
            }
            return enabled;
        }

        @Override
        public String name() {
            if (explode) {
                throw new IllegalStateException("name");
            }
            return "fake";
        }

        @Override
        public boolean has(Player player, double amount) {
            calls++;
            if (explode) {
                throw new IllegalStateException("has");
            }
            return balance >= amount;
        }

        @Override
        public boolean withdraw(Player player, double amount) {
            calls++;
            if (explode) {
                throw new IllegalStateException("withdraw");
            }
            if (failWithdraw || balance < amount) {
                return false;
            }
            balance -= amount;
            return true;
        }

        @Override
        public boolean deposit(Player player, double amount) {
            calls++;
            if (explode) {
                throw new IllegalStateException("deposit");
            }
            if (failDeposit) {
                return false;
            }
            balance += amount;
            return true;
        }
    }
}
