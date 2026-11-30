// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixSuccessEvent;
import xyz.gortex.gmcplugins.alchemist.paper.command.AlchemistCommand;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.config.CostSourceType;
import xyz.gortex.gmcplugins.alchemist.paper.config.SettingsSchema;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;
import xyz.gortex.gmcplugins.alchemist.paper.potion.TestPotionItems;
import xyz.gortex.gmcplugins.core.GCoreApi;
import xyz.gortex.gmcplugins.core.GCoreServiceKeys;
import xyz.gortex.gmcplugins.core.command.CommandDefinition;
import xyz.gortex.gmcplugins.core.command.CommandInvocation;
import xyz.gortex.gmcplugins.core.command.CommandRegistration;
import xyz.gortex.gmcplugins.core.command.CommandResult;
import xyz.gortex.gmcplugins.core.command.CommandService;
import xyz.gortex.gmcplugins.core.command.CommandSubject;
import xyz.gortex.gmcplugins.core.command.CommandSubjectType;
import xyz.gortex.gmcplugins.core.command.ParsedArguments;
import xyz.gortex.gmcplugins.core.command.SuggestionResult;
import xyz.gortex.gmcplugins.core.config.ConfigurationDefinition;
import xyz.gortex.gmcplugins.core.config.ConfigurationRegistration;
import xyz.gortex.gmcplugins.core.config.ConfigurationService;
import xyz.gortex.gmcplugins.core.config.ConfigurationSnapshot;
import xyz.gortex.gmcplugins.core.config.ReloadResult;
import xyz.gortex.gmcplugins.core.gui.GuiResult;
import xyz.gortex.gmcplugins.core.gui.GuiScope;
import xyz.gortex.gmcplugins.core.gui.GuiScreen;
import xyz.gortex.gmcplugins.core.gui.GuiService;
import xyz.gortex.gmcplugins.core.gui.GuiSession;
import xyz.gortex.gmcplugins.core.gui.GuiSubject;
import xyz.gortex.gmcplugins.core.localization.LocaleContext;
import xyz.gortex.gmcplugins.core.result.GCoreProblem;
import xyz.gortex.gmcplugins.core.result.GCoreResult;
import xyz.gortex.gmcplugins.core.scheduler.EntityTarget;
import xyz.gortex.gmcplugins.core.scheduler.RegionTarget;
import xyz.gortex.gmcplugins.core.scheduler.SchedulerScope;
import xyz.gortex.gmcplugins.core.scheduler.SchedulerService;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;
import xyz.gortex.gmcplugins.core.service.ServiceKey;
import xyz.gortex.gmcplugins.core.service.ServiceRegistry;
import xyz.gortex.gmcplugins.core.service.ServiceUnavailableException;

class AlchemistRuntimeTest {
    private static final BukkitPotionItems ITEMS = TestPotionItems.create();

    private final Fakes.FakePlayer player = new Fakes.FakePlayer();
    private final List<LogRecord> logs = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private final Configurations configurations = new Configurations();
    private final Scheduler scheduler = new Scheduler();
    private final Gui gui = new Gui();
    private final Commands commands = new Commands();
    private Logger logger;
    private boolean online = true;
    private boolean guiFails;
    private boolean commandsFail;

    @BeforeAll
    static void registerEffectTypes() {
        Fakes.registerEffectTypes();
    }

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
        player.level = 10;
    }

    private AlchemistRuntime runtime(MoneyProvider money) {
        return new AlchemistRuntime(server(), logger, api(), ITEMS, money, events::add);
    }

    private static AlchemistSettings defaults() {
        return SettingsSchema.schema().decode(CoreFakes.resourceNode("galchemist/settings.yml")).value().get();
    }

    private static AlchemistSettings vaultSettings() {
        AlchemistSettings defaults = defaults();
        return new AlchemistSettings(defaults.rules(), PriceFormula.FREE, EnumSet.of(CostSourceType.VAULT));
    }

    private static RawPotion base(String type) {
        return new RawPotion("POTION", type, false, false, Collections.<RawPotion.RawEffect>emptyList(), null, null);
    }

    private CommandResult open(AlchemistRuntime runtime) {
        return runtime.openMenu(player.id).toCompletableFuture().join();
    }

    @Test
    void registersServicesAndClosesThem() {
        AlchemistRuntime runtime = runtime(null);
        assertEquals("galchemist", configurations.definition.pluginId());
        assertEquals("galchemist", commands.definition.namespace());
        assertEquals("alchemist", commands.definition.name());
        assertEquals("galchemist", scheduler.owner);
        assertEquals("galchemist", gui.owner);
        assertSame(scheduler.entity, runtime.dispatcher(player.id));
        assertFalse(runtime.settings().isPresent());
        runtime.close();
        assertTrue(commands.closed && gui.closed && scheduler.closed && configurations.closed);
    }

    @Test
    void failedStartClosesOpenedScopes() {
        commandsFail = true;
        assertThrows(IllegalStateException.class, () -> runtime(null));
        assertTrue(gui.closed && scheduler.closed && configurations.closed);
    }

    @Test
    void opensMenuOnlyWhenReady() {
        AlchemistRuntime runtime = runtime(null);
        assertEquals("command.not-ready", open(runtime).message().get().key().value());
        configurations.settings = defaults();
        CommandResult opened = open(runtime);
        assertEquals(CommandResult.Status.SUCCESS, opened.status());
        assertFalse(opened.message().isPresent());
        assertEquals("galchemist-menu", gui.screen.id());
        assertEquals(player.id, gui.subject.playerId());
        guiFails = true;
        assertEquals("command.open-failed", open(runtime).message().get().key().value());
        online = false;
        assertEquals("command.player-only", open(runtime).message().get().key().value());
    }

    @Test
    void reportsMissingEconomy() {
        configurations.settings = vaultSettings();
        AlchemistRuntime runtime = runtime(null);
        assertFalse(runtime.economyAvailable());
        assertEquals("command.economy-missing", open(runtime).message().get().key().value());
        assertTrue(runtime.reload().toCompletableFuture().join().applied());
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("mixing is disabled")));
        player.permissions.add(AlchemistCommand.BYPASS_COST);
        assertTrue(runtime.bypass(player.proxy));
        assertFalse(open(runtime).message().isPresent());
        Money money = new Money();
        assertTrue(runtime(money).economyAvailable());
    }

    @Test
    void logsRejectedAndFailedReloads() {
        AlchemistRuntime runtime = runtime(null);
        configurations.results.add(ReloadResult.rejected(3, GCoreProblem.of("CONFIG_UNKNOWN_KEY", "x")));
        assertFalse(runtime.loadInitial().toCompletableFuture().join().applied());
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("CONFIG_UNKNOWN_KEY")));
        configurations.results.add(new IllegalStateException("closed"));
        assertTrue(runtime.reload().toCompletableFuture().isCompletedExceptionally());
        assertTrue(logs.stream().anyMatch(record -> record.getMessage().contains("reload failed")));
    }

    @Test
    void mixesWithEventsAndMoney() {
        configurations.settings = defaults();
        Money money = new Money();
        AlchemistRuntime runtime = runtime(money);
        ItemStack first = ITEMS.write(base("SPEED"));
        ItemStack second = ITEMS.write(base("STRENGTH"));
        player.inventory.slots[0] = first;
        player.inventory.slots[1] = second;
        MixResult result = runtime.mix(player.proxy, new MixSelection(0, base("SPEED"), 1),
                new MixSelection(1, base("STRENGTH"), 1), configurations.settings, false);
        assertTrue(result.succeeded());
        assertEquals(7, player.level);
        assertTrue(events.get(events.size() - 1) instanceof AlchemistMixSuccessEvent);
        assertEquals("result.name", player.inventory.slots[0].getItemMeta().getDisplayName());
        assertEquals(Optional.of(player.proxy), runtime.onlinePlayer(player.id));
        assertSame(runtime.texts(), runtime.texts());
        assertTrue(runtime.scanner().scan(player.inventory.proxy, configurations.settings.rules()).size() == 1);
    }

    @Test
    void commandRoutesToRuntime() {
        configurations.settings = defaults();
        AlchemistRuntime runtime = runtime(null);
        CommandInvocation console = CommandInvocation.of(CommandSubject.of(CommandSubjectType.CONSOLE, "CONSOLE",
                null), "alchemist", Collections.<String>emptyList(), LocaleContext.of(null, null,
                java.util.Locale.ROOT, false));
        CommandResult rejected = commands.definition.root().handler().get()
                .execute(console, ParsedArguments.empty()).toCompletableFuture().join();
        assertEquals("command.player-only", rejected.message().get().key().value());
        CommandInvocation playerInvocation = CommandInvocation.of(CommandSubject.of(CommandSubjectType.PLAYER,
                "Alchemist", player.id), "alchemist", Collections.<String>emptyList(), LocaleContext.of(null, null,
                java.util.Locale.ROOT, false));
        assertEquals(CommandResult.Status.SUCCESS, commands.definition.root().handler().get()
                .execute(playerInvocation, ParsedArguments.empty()).toCompletableFuture().join().status());
        assertEquals(AlchemistCommand.USE, commands.definition.root().permission().get());
        assertTrue(commands.definition.aliases().isEmpty());
        assertFalse(commands.definition.root().argumentType().isPresent());
        assertFalse(commands.definition.root().optional());
        assertFalse(commands.definition.root().suggestionProvider().isPresent());

        xyz.gortex.gmcplugins.core.command.CommandNode reload = commands.definition.root().children().get(0);
        assertEquals("reload", reload.name());
        assertEquals(AlchemistCommand.RELOAD, reload.permission().get());
        CommandResult applied = reload.handler().get().execute(console, ParsedArguments.empty())
                .toCompletableFuture().join();
        assertEquals("command.reload.applied", applied.message().get().key().value());
        configurations.results.add(ReloadResult.rejected(2, GCoreProblem.of("CONFIG_FIELD_MISSING", "x")
                .withContext(Collections.singletonMap("field", "cost"))));
        CommandResult invalid = reload.handler().get().execute(console, ParsedArguments.empty())
                .toCompletableFuture().join();
        assertEquals(CommandResult.Status.REJECTED, invalid.status());
        assertEquals("cost", invalid.message().get().arguments().get("field").get().value());
        configurations.results.add(ReloadResult.rejected(2, GCoreProblem.of("CONFIG_FILE", "x")));
        assertEquals("-", reload.handler().get().execute(console, ParsedArguments.empty()).toCompletableFuture()
                .join().message().get().arguments().get("field").get().value());
        configurations.results.add(new IllegalStateException("closed"));
        assertEquals("command.reload.failed", reload.handler().get().execute(console, ParsedArguments.empty())
                .toCompletableFuture().join().message().get().key().value());
    }

    private Server server() {
        return (Server) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Server.class},
                (proxy, method, args) -> {
                    if ("getPlayer".equals(method.getName()) && args[0] instanceof UUID) {
                        return online && player.id.equals(args[0]) ? player.proxy : null;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private GCoreApi api() {
        ServiceRegistry registry = new ServiceRegistry() {
            @Override
            public <T> Optional<T> find(ServiceKey<T> key) {
                return Optional.of(require(key));
            }

            @Override
            public <T> T require(ServiceKey<T> key) throws ServiceUnavailableException {
                Object service;
                if (key.equals(GCoreServiceKeys.CONFIGURATION)) {
                    service = configurations;
                } else if (key.equals(GCoreServiceKeys.LOCALIZATION)) {
                    service = new CoreFakes.Localization();
                } else if (key.equals(GCoreServiceKeys.SCHEDULER)) {
                    service = scheduler;
                } else if (key.equals(GCoreServiceKeys.GUI)) {
                    service = gui;
                } else if (key.equals(GCoreServiceKeys.COMMANDS)) {
                    service = commands;
                } else {
                    throw new UnsupportedOperationException(key.toString());
                }
                return key.type().cast(service);
            }
        };
        return () -> registry;
    }

    private final class Configurations implements ConfigurationService {
        ConfigurationDefinition<?> definition;
        AlchemistSettings settings;
        boolean closed;
        final Deque<Object> results = new ArrayDeque<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> ConfigurationRegistration<T> register(ConfigurationDefinition<T> value) {
            definition = value;
            return new ConfigurationRegistration<T>() {
                @Override
                public ConfigurationSnapshot<T> snapshot() {
                    if (settings == null) {
                        throw new IllegalStateException("not loaded");
                    }
                    return ConfigurationSnapshot.of((T) settings, 1, 1);
                }

                @Override
                public CompletionStage<GCoreResult<java.nio.file.Path>> writeMigrated() {
                    throw new UnsupportedOperationException();
                }

                @Override
                public void close() {
                    closed = true;
                }
            };
        }

        @Override
        public CompletionStage<ReloadResult> reloadAll() {
            Object next = results.isEmpty() ? ReloadResult.applied(1, 2) : results.poll();
            if (next instanceof RuntimeException) {
                throw (RuntimeException) next;
            }
            return CompletableFuture.completedFuture((ReloadResult) next);
        }
    }

    private final class Scheduler implements SchedulerService, SchedulerScope {
        final CoreFakes.Dispatcher entity = new CoreFakes.Dispatcher();
        final CoreFakes.Dispatcher async = new CoreFakes.Dispatcher();
        String owner;
        boolean closed;

        @Override
        public SchedulerScope openScope(String ownerId) {
            owner = ownerId;
            return this;
        }

        @Override
        public String ownerId() {
            return owner;
        }

        @Override
        public TaskDispatcher global() {
            throw new UnsupportedOperationException();
        }

        @Override
        public TaskDispatcher region(RegionTarget target) {
            throw new UnsupportedOperationException();
        }

        @Override
        public TaskDispatcher entity(EntityTarget target) {
            return entity;
        }

        @Override
        public TaskDispatcher async() {
            return async;
        }

        @Override
        public boolean closed() {
            return closed;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private final class Gui implements GuiService, GuiScope {
        String owner;
        boolean closed;
        GuiSubject subject;
        GuiScreen screen;

        @Override
        public GuiScope openScope(String ownerId) {
            owner = ownerId;
            return this;
        }

        @Override
        public String ownerId() {
            return owner;
        }

        @Override
        public CompletionStage<GuiResult> open(GuiSubject value, GuiScreen opened) {
            subject = value;
            screen = opened;
            if (guiFails) {
                return CompletableFuture.completedFuture(GuiResult.failure(GuiResult.Status.FAILED,
                        GCoreProblem.of("GUI_BACKEND_FAILED", "x")));
            }
            GuiSession session = (GuiSession) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {GuiSession.class},
                    (proxy, method, args) -> "revision".equals(method.getName()) ? Long.valueOf(1L) : null);
            return CompletableFuture.completedFuture(GuiResult.opened(session));
        }

        @Override
        public boolean closed() {
            return closed;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private final class Commands implements CommandService {
        CommandDefinition definition;
        boolean closed;

        @Override
        public CommandRegistration register(CommandDefinition value) {
            if (commandsFail) {
                throw new IllegalStateException("command name is taken");
            }
            definition = value;
            return new CommandRegistration() {
                @Override
                public CommandDefinition definition() {
                    return definition;
                }

                @Override
                public void close() {
                    closed = true;
                }
            };
        }

        @Override
        public CompletionStage<CommandResult> execute(CommandInvocation invocation) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletionStage<SuggestionResult> suggest(CommandInvocation invocation) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class Money implements MoneyProvider {
        @Override
        public boolean available() {
            return true;
        }

        @Override
        public boolean has(Player player, BigDecimal amount) {
            return true;
        }

        @Override
        public boolean withdraw(Player player, BigDecimal amount) {
            return true;
        }

        @Override
        public boolean deposit(Player player, BigDecimal amount) {
            return true;
        }

        @Override
        public String name() {
            return "test";
        }
    }
}
