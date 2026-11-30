// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import xyz.gortex.gmcplugins.alchemist.paper.CoreFakes;
import xyz.gortex.gmcplugins.core.config.ConfigurationDefinition;
import xyz.gortex.gmcplugins.core.config.ConfigurationRegistration;
import xyz.gortex.gmcplugins.core.config.ConfigurationService;
import xyz.gortex.gmcplugins.core.config.ReloadResult;
import xyz.gortex.gmcplugins.core.result.GCoreProblem;
import xyz.gortex.gmcplugins.core.scheduler.TaskStatus;

class ReloadsAndFilesTest {
    private static final ReloadResult BUSY = ReloadResult.rejected(1, GCoreProblem.of(Reloads.ALREADY_RUNNING, "x"));
    private static final ReloadResult INVALID = ReloadResult.rejected(1, GCoreProblem.of("CONFIG_UNKNOWN_KEY", "x"));
    private static final ReloadResult APPLIED = ReloadResult.applied(1, 2);

    /** Отдаёт заранее заданные результаты. */
    static final class Configurations implements ConfigurationService {
        final Deque<Object> results = new ArrayDeque<>();
        int calls;

        @Override
        public <T> ConfigurationRegistration<T> register(ConfigurationDefinition<T> definition) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletionStage<ReloadResult> reloadAll() {
            calls++;
            Object next = results.isEmpty() ? APPLIED : results.poll();
            if (next instanceof RuntimeException) {
                throw (RuntimeException) next;
            }
            if (next instanceof Throwable) {
                CompletableFuture<ReloadResult> failed = new CompletableFuture<>();
                failed.completeExceptionally((Throwable) next);
                return failed;
            }
            return CompletableFuture.completedFuture((ReloadResult) next);
        }
    }

    @Test
    void retriesWhileAnotherReloadRuns() {
        Configurations configurations = new Configurations();
        configurations.results.add(BUSY);
        configurations.results.add(BUSY);
        configurations.results.add(APPLIED);
        CoreFakes.Dispatcher async = new CoreFakes.Dispatcher();
        ReloadResult result = new Reloads(configurations, async).reload().toCompletableFuture().join();
        assertTrue(result.applied());
        assertEquals(3, configurations.calls);
        assertEquals(Reloads.PAUSE, async.delays.get(0));
    }

    @Test
    void invalidConfigIsNotRetried() {
        Configurations configurations = new Configurations();
        configurations.results.add(INVALID);
        ReloadResult result = new Reloads(configurations, new CoreFakes.Dispatcher()).reload()
                .toCompletableFuture().join();
        assertFalse(result.applied());
        assertEquals(1, configurations.calls);
    }

    @Test
    void retriesAreBounded() {
        Configurations configurations = new Configurations();
        for (int i = 0; i < 20; i++) {
            configurations.results.add(BUSY);
        }
        ReloadResult result = new Reloads(configurations, new CoreFakes.Dispatcher()).reload()
                .toCompletableFuture().join();
        assertSame(BUSY, result);
        assertEquals(Reloads.MAX_ATTEMPTS, configurations.calls);
    }

    @Test
    void schedulerRefusalEndsRetry() {
        Configurations configurations = new Configurations();
        configurations.results.add(BUSY);
        CoreFakes.Dispatcher rejected = new CoreFakes.Dispatcher();
        rejected.status = TaskStatus.REJECTED;
        assertSame(BUSY, new Reloads(configurations, rejected).reload().toCompletableFuture().join());
        configurations.results.add(BUSY);
        CoreFakes.Dispatcher closed = new CoreFakes.Dispatcher();
        closed.throwOnExecute = true;
        assertSame(BUSY, new Reloads(configurations, closed).reload().toCompletableFuture().join());
    }

    @Test
    void failuresPropagate() {
        Configurations configurations = new Configurations();
        configurations.results.add(new IllegalStateException("closed"));
        assertThrows(CompletionException.class, () -> new Reloads(configurations, new CoreFakes.Dispatcher())
                .reload().toCompletableFuture().join());
        configurations.results.add(new java.io.IOException("io"));
        assertThrows(CompletionException.class, () -> new Reloads(configurations, new CoreFakes.Dispatcher())
                .reload().toCompletableFuture().join());
    }

    @Test
    void installsDefaultsOnceWithoutOverwriting(@TempDir Path core) throws IOException {
        DefaultFiles files = new DefaultFiles(core, path -> getClass().getClassLoader().getResourceAsStream(path));
        assertEquals(core.resolve("configs/galchemist/settings.yml"), files.settingsFile());
        assertEquals(core.resolve("locales/galchemist/ru_RU.yml"), files.localeFile());
        assertTrue(files.install());
        assertTrue(new String(Files.readAllBytes(files.settingsFile()), StandardCharsets.UTF_8)
                .contains("schema-version: 1"));
        byte[] edited = "schema-version: 1\ncost:\n  sources: [free]\n".getBytes(StandardCharsets.UTF_8);
        Files.write(files.settingsFile(), edited);
        assertFalse(files.install());
        assertArrayEquals(edited, Files.readAllBytes(files.settingsFile()));
        assertTrue(Files.size(files.localeFile()) > 0);
    }

    @Test
    void missingBundledResourceFails(@TempDir Path core) throws IOException {
        DefaultFiles files = new DefaultFiles(core, path -> null);
        assertThrows(IOException.class, files::install);
        DefaultFiles racing = new DefaultFiles(core, path -> {
            try {
                Files.createDirectories(core.resolve("configs/galchemist"));
                Files.write(core.resolve("configs/" + path), new byte[] {1});
            } catch (IOException failure) {
                throw new IllegalStateException(failure);
            }
            return new ByteArrayInputStream(new byte[] {2});
        });
        // Файл появился между проверкой и копированием: файл оператора сохраняется.
        assertTrue(racing.install());
        assertArrayEquals(new byte[] {1}, Files.readAllBytes(racing.settingsFile()));
    }
}
