// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.event.Event;
import xyz.gortex.gmcplugins.alchemist.paper.command.AlchemistCommand;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.config.Reloads;
import xyz.gortex.gmcplugins.alchemist.paper.config.MenuLayout;
import xyz.gortex.gmcplugins.alchemist.paper.config.SettingsSchema;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.gui.AlchemistMenu;
import xyz.gortex.gmcplugins.alchemist.paper.gui.DepositMenu;
import xyz.gortex.gmcplugins.alchemist.paper.gui.InventoryScanner;
import xyz.gortex.gmcplugins.alchemist.paper.gui.MenuEnvironment;
import xyz.gortex.gmcplugins.alchemist.paper.gui.Texts;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixTransaction;
import xyz.gortex.gmcplugins.alchemist.paper.mix.ResultItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.core.GCoreApi;
import xyz.gortex.gmcplugins.core.GCoreServiceKeys;
import xyz.gortex.gmcplugins.core.command.CommandRegistration;
import xyz.gortex.gmcplugins.core.command.CommandResult;
import xyz.gortex.gmcplugins.core.config.ConfigurationRegistration;
import xyz.gortex.gmcplugins.core.config.ConfigurationService;
import xyz.gortex.gmcplugins.core.config.ReloadResult;
import xyz.gortex.gmcplugins.core.gui.GuiScope;
import xyz.gortex.gmcplugins.core.gui.GuiSubject;
import xyz.gortex.gmcplugins.core.scheduler.EntityTarget;
import xyz.gortex.gmcplugins.core.scheduler.SchedulerScope;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;

/**
 * Сервисы G-Alchemist поверх G-Core: конфиг, команды, меню и операция смешивания.
 * Создаётся при включении плагина и закрывается при выключении.
 */
public final class AlchemistRuntime implements MenuEnvironment, AlchemistCommand.Actions, AutoCloseable {
    private final Server server;
    private final Logger logger;
    private final BukkitPotionItems items;
    private final MoneyProvider money;
    private final Consumer<Event> events;
    private final Texts texts;
    private final InventoryScanner scanner;
    private final ResultItems results;
    private final ConfigurationRegistration<AlchemistSettings> settings;
    private final SchedulerScope scheduler;
    private final GuiScope gui;
    private final Reloads reloads;
    private final CommandRegistration command;
    private ConfigurationRegistration<MenuLayout> menuLayout;
    private DepositMenu depositMenu;

    /**
     * @param money провайдер денег или {@code null}, если модуль Vault не найден
     */
    public AlchemistRuntime(Server server, Logger logger, GCoreApi api, BukkitPotionItems items,
                            MoneyProvider money, Consumer<Event> events) {
        this.server = Objects.requireNonNull(server, "server");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.items = Objects.requireNonNull(items, "items");
        this.money = money;
        this.events = Objects.requireNonNull(events, "events");
        this.texts = new Texts(api.services().require(GCoreServiceKeys.LOCALIZATION));
        this.scanner = new InventoryScanner(items);
        this.results = new ResultItems(items, texts);
        ConfigurationService configurations = api.services().require(GCoreServiceKeys.CONFIGURATION);
        SchedulerScope openedScheduler = null;
        GuiScope openedGui = null;
        ConfigurationRegistration<AlchemistSettings> registered = null;
        try {
            registered = configurations.register(SettingsSchema.definition());
            openedScheduler = api.services().require(GCoreServiceKeys.SCHEDULER).openScope(Texts.NAMESPACE);
            openedGui = api.services().require(GCoreServiceKeys.GUI).openScope(Texts.NAMESPACE);
            this.settings = registered;
            this.scheduler = openedScheduler;
            this.gui = openedGui;
            this.reloads = new Reloads(configurations, openedScheduler.async());
            this.command = api.services().require(GCoreServiceKeys.COMMANDS).register(new AlchemistCommand(this));
        } catch (RuntimeException failure) {
            closeQuietly(openedGui);
            closeQuietly(openedScheduler);
            closeQuietly(registered);
            throw failure;
        }
    }

    void installMenu(Plugin owner, GCoreApi api) {
        this.menuLayout = api.services().require(GCoreServiceKeys.CONFIGURATION).register(MenuLayout.definition());
        this.depositMenu = new DepositMenu(owner, this, items, this::layout, (player, first, second, settings,
                session, displayed) -> new MixTransaction(player, first, second, context(settings, bypass(player)),
                session.getInventory(), () -> session.active(player) && player.hasPermission(AlchemistCommand.USE),
                price -> depositMenu.confirmPrice(player, session, displayed, price)).execute());
        server.getPluginManager().registerEvents(depositMenu, owner);
    }

    private MenuLayout layout() {
        try {
            return menuLayout.snapshot().value();
        } catch (IllegalStateException notReady) {
            return null;
        }
    }

    /** Начальная загрузка настроек; ошибка конфига пишется в журнал, смешивание недоступно. */
    public CompletionStage<ReloadResult> loadInitial() {
        return reload();
    }

    @Override
    public CompletionStage<ReloadResult> reload() {
        return reloads.reload().whenComplete((result, failure) -> {
            if (failure != null) {
                logger.log(Level.SEVERE, "G-Alchemist: configuration reload failed", failure);
            } else if (!result.applied()) {
                logger.severe("G-Alchemist: configuration rejected: " + result.problem().get().code() + " "
                        + result.problem().get().context() + "; the previous settings stay active");
            } else {
                warnIfEconomyMissing();
            }
        });
    }

    private void warnIfEconomyMissing() {
        Optional<AlchemistSettings> current = settings();
        if (current.isPresent() && current.get().requiresEconomy() && !economyAvailable()) {
            logger.warning("G-Alchemist: cost.sources contains vault, but no Vault economy is available;"
                    + " mixing is disabled");
        }
    }

    @Override
    public CompletionStage<CommandResult> openMenu(UUID playerId) {
        return openMenu(playerId, false);
    }

    @Override
    public CompletionStage<CommandResult> openNativeMenu(UUID playerId) {
        return openMenu(playerId, true);
    }

    private CompletionStage<CommandResult> openMenu(UUID playerId, boolean nativeOnly) {
        Player player = server.getPlayer(playerId);
        Optional<AlchemistSettings> current = settings();
        if (player == null) {
            return CompletableFuture.completedFuture(CommandResult.rejected(Texts.message("command.player-only")));
        }
        if (!current.isPresent()) {
            return CompletableFuture.completedFuture(CommandResult.rejected(Texts.message("command.not-ready")));
        }
        if (depositMenu != null) {
            MenuLayout layout = layout();
            if (layout == null) {
                return CompletableFuture.completedFuture(CommandResult.rejected(Texts.message("command.not-ready")));
            }
            if (layout.usesDeluxeMenus() && !nativeOnly && openDeluxeMenus(player, layout)) {
                return CompletableFuture.completedFuture(CommandResult.success(null));
            }
            depositMenu.open(player, layout);
            return CompletableFuture.completedFuture(CommandResult.success(null));
        }
        AlchemistMenu menu = new AlchemistMenu(playerId, this, logger);
        boolean economyMissing = current.get().requiresEconomy() && !economyAvailable() && !bypass(player);
        return gui.open(GuiSubject.of(playerId, player.getName()), menu.open(player, current.get()))
                .thenApply(result -> {
                    if (!result.successful()) {
                        return CommandResult.rejected(Texts.message("command.open-failed"));
                    }
                    return CommandResult.success(economyMissing ? Texts.message("command.economy-missing") : null);
                });
    }

    private boolean openDeluxeMenus(Player player, MenuLayout layout) {
        Plugin deluxeMenus = server.getPluginManager().getPlugin("DeluxeMenus");
        PluginCommand command = server.getPluginCommand("dm");
        if (deluxeMenus == null || !deluxeMenus.isEnabled() || command == null || command.getPlugin() != deluxeMenus) {
            return false;
        }
        return command.execute(server.getConsoleSender(), "dm",
                new String[] {"open", layout.deluxeMenu(), player.getName()});
    }

    @Override
    public Optional<Player> onlinePlayer(UUID playerId) {
        return Optional.ofNullable(server.getPlayer(playerId));
    }

    @Override
    public TaskDispatcher dispatcher(UUID playerId) {
        return scheduler.entity(EntityTarget.of(playerId));
    }

    @Override
    public Optional<AlchemistSettings> settings() {
        try {
            return Optional.of(settings.snapshot().value());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }

    @Override
    public boolean economyAvailable() {
        return money != null && money.available();
    }

    @Override
    public boolean bypass(Player player) {
        return player.hasPermission(AlchemistCommand.BYPASS_COST);
    }

    @Override
    public InventoryScanner scanner() {
        return scanner;
    }

    @Override
    public Texts texts() {
        return texts;
    }

    @Override
    public MixResult mix(Player player, MixSelection first, MixSelection second, AlchemistSettings current,
                         boolean bypass) {
        return new MixTransaction(player, first, second, context(current, bypass)).execute();
    }

    private MixTransaction.Context context(AlchemistSettings current, boolean bypass) {
        return new MixTransaction.Context(current.rules(), current.price(), bypass,
                economyAvailable() ? money : null, items, results, events, logger);
    }

    @Override
    public void close() {
        closeQuietly(command);
        closeQuietly(depositMenu);
        closeQuietly(menuLayout);
        closeQuietly(gui);
        closeQuietly(scheduler);
        closeQuietly(settings);
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception failure) {
            logger.log(Level.WARNING, "G-Alchemist: shutdown step failed", failure);
        }
    }
}
