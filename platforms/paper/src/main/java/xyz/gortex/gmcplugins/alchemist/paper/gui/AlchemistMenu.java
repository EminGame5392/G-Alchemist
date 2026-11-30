// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.core.gui.GuiAction;
import xyz.gortex.gmcplugins.core.gui.GuiInteraction;
import xyz.gortex.gmcplugins.core.gui.GuiScreen;
import xyz.gortex.gmcplugins.core.gui.GuiUpdate;
import xyz.gortex.gmcplugins.core.scheduler.TaskHandle;
import xyz.gortex.gmcplugins.core.scheduler.TaskStatus;

/**
 * Одно открытое меню игрока. Действия G-Core приходят вне главного потока, поэтому
 * каждое действие переносится в главный поток игрока; там инвентарь читается заново.
 * На одну ревизию экрана обрабатывается одно действие (CAS): повторный клик и клик
 * по устаревшему экрану ничего не делают, повторное «Смешать» не выполнится.
 */
public final class AlchemistMenu implements MenuRenderer.Actions {
    private final UUID playerId;
    private final MenuEnvironment environment;
    private final MenuRenderer renderer;
    private final Logger logger;
    private final AtomicLong handledRevision = new AtomicLong(-1L);
    private volatile MenuState state = MenuState.initial(java.util.Collections.<PotionEntry>emptyList());

    public AlchemistMenu(UUID playerId, MenuEnvironment environment, Logger logger) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.environment = Objects.requireNonNull(environment, "environment");
        this.renderer = new MenuRenderer(environment.texts());
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Первый экран; вызывается в главном потоке. */
    public GuiScreen open(Player player, AlchemistSettings settings) {
        state = MenuState.initial(environment.scanner().scan(player.getInventory(), settings.rules()));
        return render(player, state, settings);
    }

    MenuState state() {
        return state;
    }

    @Override
    public GuiAction potion(PotionEntry clicked) {
        return interaction -> onMain(interaction, (player, current) -> {
            for (PotionEntry entry : current.entries()) {
                if (entry.sameAs(clicked)) {
                    if (!entry.selectable()) {
                        return current.withStatus(entry.snapshot().isPresent()
                                ? Reasons.message(entry.rejection().get(), environment.texts())
                                : Texts.message(Reasons.UNSUPPORTED));
                    }
                    return current.toggle(entry);
                }
            }
            return current.withStatus(Texts.message("status.selection-changed"));
        });
    }

    @Override
    public GuiAction page(int page) {
        return interaction -> onMain(interaction, (player, current) -> current.withPage(page));
    }

    @Override
    public GuiAction close() {
        return interaction -> claim(interaction)
                ? CompletableFuture.completedFuture(GuiUpdate.close())
                : CompletableFuture.completedFuture(GuiUpdate.noChange());
    }

    @Override
    public GuiAction mix() {
        return interaction -> onMain(interaction, this::mixOnMain);
    }

    private MenuState mixOnMain(Player player, MenuState current) {
        AlchemistSettings settings = environment.settings().get();
        Optional<MixOutcome> outcome = MenuRenderer.preview(current, settings);
        if (!outcome.isPresent()) {
            return current.withStatus(Texts.message("status.select-two"));
        }
        if (!outcome.get().isMixed()) {
            return current.withStatus(Reasons.message(outcome.get(), environment.texts()));
        }
        boolean bypass = environment.bypass(player);
        if (settings.requiresEconomy() && !bypass && !environment.economyAvailable()) {
            return current.withStatus(Reasons.message(MixFailReason.ECONOMY_UNAVAILABLE,
                    java.util.Collections.<EffectKey>emptyList(), environment.texts()));
        }
        MixResult result = environment.mix(player, current.first().get().selection(),
                current.second().get().selection(), settings, bypass);
        List<PotionEntry> fresh = environment.scanner().scan(player.getInventory(), settings.rules());
        if (result.succeeded()) {
            return current.cleared(fresh, Texts.message("status.mixed"));
        }
        return current.refresh(fresh, null)
                .withStatus(Reasons.message(result.reason().get(), result.effects(), environment.texts()));
    }

    /** CAS: первое действие этой ревизии экрана. */
    private boolean claim(GuiInteraction interaction) {
        long revision = interaction.revision();
        while (true) {
            long previous = handledRevision.get();
            if (revision <= previous) {
                return false;
            }
            if (handledRevision.compareAndSet(previous, revision)) {
                return true;
            }
        }
    }

    private CompletionStage<GuiUpdate> onMain(GuiInteraction interaction,
                                              BiFunction<Player, MenuState, MenuState> step) {
        if (!claim(interaction)) {
            return CompletableFuture.completedFuture(GuiUpdate.noChange());
        }
        CompletableFuture<GuiUpdate> update = new CompletableFuture<>();
        TaskHandle handle;
        try {
            handle = environment.dispatcher(playerId).execute(execution -> update.complete(apply(step)));
        } catch (RuntimeException rejected) {
            update.complete(GuiUpdate.close());
            return update;
        }
        TaskStatus status = handle.status();
        if (status == TaskStatus.REJECTED || status == TaskStatus.FAILED || status == TaskStatus.CANCELLED) {
            update.complete(GuiUpdate.close());
        }
        return update;
    }

    private GuiUpdate apply(BiFunction<Player, MenuState, MenuState> step) {
        try {
            Optional<Player> player = environment.onlinePlayer(playerId);
            Optional<AlchemistSettings> settings = environment.settings();
            if (!player.isPresent() || !settings.isPresent()) {
                return GuiUpdate.close();
            }
            List<PotionEntry> fresh = environment.scanner().scan(player.get().getInventory(), settings.get().rules());
            MenuState next = step.apply(player.get(),
                    state.refresh(fresh, Texts.message("status.selection-changed")));
            state = next;
            return GuiUpdate.replace(render(player.get(), next, settings.get()));
        } catch (RuntimeException failure) {
            logger.log(Level.SEVERE, "G-Alchemist: menu action failed", failure);
            return GuiUpdate.close();
        }
    }

    private GuiScreen render(Player player, MenuState value, AlchemistSettings settings) {
        return renderer.render(value, new MenuRenderer.View(settings, environment.bypass(player),
                environment.economyAvailable()), this);
    }
}
