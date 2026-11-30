// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import xyz.gortex.gmcplugins.core.config.ConfigurationService;
import xyz.gortex.gmcplugins.core.config.ReloadResult;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;
import xyz.gortex.gmcplugins.core.scheduler.TaskHandle;
import xyz.gortex.gmcplugins.core.scheduler.TaskStatus;

/**
 * {@code reloadAll()} с ограниченным повтором: G-Core отклоняет перезагрузку с
 * {@code RELOAD_ALREADY_RUNNING}, пока идёт другая, в том числе начальная загрузка ядра.
 * Отказ из-за ошибки конфига не повторяется: прежний снимок остаётся активным.
 */
public final class Reloads {
    public static final String ALREADY_RUNNING = "RELOAD_ALREADY_RUNNING";
    static final int MAX_ATTEMPTS = 10;
    static final Duration PAUSE = Duration.ofMillis(500);

    private final ConfigurationService configurations;
    private final TaskDispatcher async;

    public Reloads(ConfigurationService configurations, TaskDispatcher async) {
        this.configurations = Objects.requireNonNull(configurations, "configurations");
        this.async = Objects.requireNonNull(async, "async");
    }

    public CompletionStage<ReloadResult> reload() {
        CompletableFuture<ReloadResult> result = new CompletableFuture<>();
        attempt(1, result);
        return result;
    }

    private void attempt(int number, CompletableFuture<ReloadResult> result) {
        CompletionStage<ReloadResult> stage;
        try {
            stage = configurations.reloadAll();
        } catch (RuntimeException failure) {
            result.completeExceptionally(failure);
            return;
        }
        stage.whenComplete((reload, failure) -> {
            if (failure != null) {
                result.completeExceptionally(failure);
            } else if (!busy(reload) || number >= MAX_ATTEMPTS) {
                result.complete(reload);
            } else {
                retry(number + 1, reload, result);
            }
        });
    }

    private void retry(int number, ReloadResult last, CompletableFuture<ReloadResult> result) {
        try {
            TaskHandle handle = async.schedule(PAUSE, execution -> attempt(number, result));
            TaskStatus status = handle.status();
            if (status == TaskStatus.REJECTED || status == TaskStatus.FAILED || status == TaskStatus.CANCELLED) {
                result.complete(last);
            }
        } catch (RuntimeException rejected) {
            result.complete(last);
        }
    }

    private static boolean busy(ReloadResult reload) {
        return !reload.applied() && ALREADY_RUNNING.equals(reload.problem().get().code());
    }
}
