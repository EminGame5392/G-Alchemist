// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;

/** Зависимости меню от сервера и плагина; в тестах подменяется фейком. */
public interface MenuEnvironment {
    /** Онлайн-игрок; вызывается в главном потоке. */
    Optional<Player> onlinePlayer(UUID playerId);

    /** Главный поток для задач игрока. */
    TaskDispatcher dispatcher(UUID playerId);

    /** Текущий снимок настроек или пусто, если конфиг ещё не загружен. */
    Optional<AlchemistSettings> settings();

    boolean economyAvailable();

    /** Право {@code galchemist.bypass.cost}. */
    boolean bypass(Player player);

    InventoryScanner scanner();

    Texts texts();

    /** Атомарная операция смешивания в главном потоке. */
    MixResult mix(Player player, MixSelection first, MixSelection second, AlchemistSettings settings, boolean bypass);
}
