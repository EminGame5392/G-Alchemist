// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.vault;

import java.util.logging.Logger;
import org.bukkit.Server;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProviderFactory;

/** Фабрика для {@link java.util.ServiceLoader}; классы Vault при создании не загружаются. */
public final class VaultMoneyFactory implements MoneyProviderFactory {
    @Override
    public MoneyProvider create(Server server, Logger logger) {
        return VaultMoney.forServer(server, logger);
    }
}
