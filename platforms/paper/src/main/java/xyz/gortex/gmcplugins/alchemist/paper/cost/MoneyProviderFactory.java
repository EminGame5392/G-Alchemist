// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.util.logging.Logger;
import org.bukkit.Server;

/**
 * Поставщик денег, подключаемый через {@link java.util.ServiceLoader}. Модуль
 * {@code integrations:vault} регистрирует свою фабрику; ядро плагина на Vault не ссылается.
 */
public interface MoneyProviderFactory {
    MoneyProvider create(Server server, Logger logger);
}
