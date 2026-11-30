// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.command;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import xyz.gortex.gmcplugins.alchemist.paper.gui.Texts;
import xyz.gortex.gmcplugins.core.command.ArgumentType;
import xyz.gortex.gmcplugins.core.command.CommandDefinition;
import xyz.gortex.gmcplugins.core.command.CommandHandler;
import xyz.gortex.gmcplugins.core.command.CommandNode;
import xyz.gortex.gmcplugins.core.command.CommandResult;
import xyz.gortex.gmcplugins.core.command.CommandSubjectType;
import xyz.gortex.gmcplugins.core.command.SuggestionProvider;
import xyz.gortex.gmcplugins.core.config.ReloadResult;

/**
 * {@code /alchemist} (namespace {@code galchemist}) — меню, только игрок;
 * {@code /alchemist reload} — перезагрузка конфигураций G-Core. Handler G-Core вызывает
 * в главном потоке. Право корня проверяется и для подкоманды, поэтому {@code reload}
 * требует {@code galchemist.use} и {@code galchemist.reload}.
 */
public final class AlchemistCommand implements CommandDefinition {
    public static final String NAME = "alchemist";
    public static final String USE = "galchemist.use";
    public static final String RELOAD = "galchemist.reload";
    public static final String BYPASS_COST = "galchemist.bypass.cost";

    /** Действия команды; реализует runtime плагина. */
    public interface Actions {
        /** Открыть меню игроку в главном потоке. */
        CompletionStage<CommandResult> openMenu(UUID playerId);

        default CompletionStage<CommandResult> openNativeMenu(UUID playerId) {
            return openMenu(playerId);
        }

        CompletionStage<ReloadResult> reload();
    }

    private final CommandNode root;

    public AlchemistCommand(Actions actions) {
        CommandNode reload = node("reload", Collections.<CommandNode>emptyList(), RELOAD,
                (invocation, arguments) -> reload(actions));
        CommandNode mix = node("mix", Collections.<CommandNode>emptyList(), USE, (invocation, arguments) -> {
            if (invocation.subject().type() != CommandSubjectType.PLAYER
                    || !invocation.subject().uniqueId().isPresent()) {
                return done(CommandResult.rejected(Texts.message("command.player-only")));
            }
            return actions.openNativeMenu(invocation.subject().uniqueId().get());
        });
        root = node(NAME, java.util.Arrays.asList(reload, mix), USE, (invocation, arguments) -> {
            if (invocation.subject().type() != CommandSubjectType.PLAYER
                    || !invocation.subject().uniqueId().isPresent()) {
                return done(CommandResult.rejected(Texts.message("command.player-only")));
            }
            return actions.openMenu(invocation.subject().uniqueId().get());
        });
    }

    @Override
    public String namespace() {
        return Texts.NAMESPACE;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<String> aliases() {
        return Collections.emptySet();
    }

    @Override
    public CommandNode root() {
        return root;
    }

    private static CompletionStage<CommandResult> reload(Actions actions) {
        CompletableFuture<CommandResult> result = new CompletableFuture<>();
        actions.reload().whenComplete((reload, failure) -> {
            if (failure != null) {
                result.complete(CommandResult.rejected(Texts.message("command.reload.failed")));
            } else if (reload.applied()) {
                result.complete(CommandResult.success(Texts.message("command.reload.applied",
                        "revision", reload.activeRevision())));
            } else {
                String field = reload.problem().get().context().get("field");
                result.complete(CommandResult.rejected(Texts.message("command.reload.rejected",
                        "code", reload.problem().get().code(), "field", field == null ? "-" : field)));
            }
        });
        return result;
    }

    private static CompletionStage<CommandResult> done(CommandResult result) {
        return CompletableFuture.completedFuture(result);
    }

    private static CommandNode node(String name, List<CommandNode> children, String permission,
                                    CommandHandler handler) {
        return new CommandNode() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Optional<ArgumentType<?>> argumentType() {
                return Optional.empty();
            }

            @Override
            public boolean optional() {
                return false;
            }

            @Override
            public List<CommandNode> children() {
                return children;
            }

            @Override
            public Optional<String> permission() {
                return Optional.ofNullable(permission);
            }

            @Override
            public Optional<CommandHandler> handler() {
                return Optional.ofNullable(handler);
            }

            @Override
            public Optional<SuggestionProvider> suggestionProvider() {
                return Optional.empty();
            }
        };
    }
}
