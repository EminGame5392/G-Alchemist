// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import xyz.gortex.gmcplugins.core.config.ConfigNode;
import xyz.gortex.gmcplugins.core.config.ConfigNodes;
import xyz.gortex.gmcplugins.core.localization.LocaleContext;
import xyz.gortex.gmcplugins.core.localization.LocalizationService;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;
import xyz.gortex.gmcplugins.core.localization.MessageArgument;
import xyz.gortex.gmcplugins.core.localization.MessageArguments;
import xyz.gortex.gmcplugins.core.localization.MessageKey;
import xyz.gortex.gmcplugins.core.result.GCoreProblem;
import xyz.gortex.gmcplugins.core.scheduler.ScheduledTask;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;
import xyz.gortex.gmcplugins.core.scheduler.TaskHandle;
import xyz.gortex.gmcplugins.core.scheduler.TaskStatus;
import xyz.gortex.gmcplugins.core.scheduler.TaskTarget;

/** Фейки сервисов G-Core и разбор YAML ресурсов в {@link ConfigNode}. */
public final class CoreFakes {
    private CoreFakes() {
    }

    /** Ресурс {@code src/main/resources} как дерево конфига; {@code schema-version} убирается, как в G-Core. */
    public static ConfigNode resourceNode(String path) {
        Object tree = loadYaml(path);
        ConfigNode node = node(tree);
        Map<String, ConfigNode> values = new LinkedHashMap<>(node.mapping());
        values.remove("schema-version");
        return ConfigNodes.mapping(values);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> resourceMap(String path) {
        return (Map<String, Object>) loadYaml(path);
    }

    private static Object loadYaml(String path) {
        try (InputStream input = CoreFakes.class.getClassLoader().getResourceAsStream(path);
             Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return new org.yaml.snakeyaml.Yaml().load(reader);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    @SuppressWarnings("unchecked")
    public static ConfigNode node(Object value) {
        if (value == null) {
            return ConfigNodes.nullNode();
        }
        if (value instanceof Map) {
            Map<String, ConfigNode> mapping = new LinkedHashMap<>();
            for (Map.Entry<Object, Object> entry : ((Map<Object, Object>) value).entrySet()) {
                mapping.put(String.valueOf(entry.getKey()), node(entry.getValue()));
            }
            return ConfigNodes.mapping(mapping);
        }
        if (value instanceof List) {
            List<ConfigNode> sequence = new ArrayList<>();
            for (Object element : (List<Object>) value) {
                sequence.add(node(element));
            }
            return ConfigNodes.sequence(sequence);
        }
        return ConfigNodes.scalar(String.valueOf(value));
    }

    /** {@code renderPlain} возвращает {@code ключ[арг=значение,...]}. */
    public static final class Localization implements LocalizationService {
        @Override
        public LocalizedMessage message(MessageKey key, MessageArguments arguments) {
            return LocalizedMessage.of(key, arguments);
        }

        @Override
        public String renderPlain(LocalizedMessage message, LocaleContext localeContext) {
            return render(message);
        }

        public static String render(LocalizedMessage message) {
            StringBuilder text = new StringBuilder(message.key().value());
            if (!message.arguments().asMap().isEmpty()) {
                text.append('[');
                boolean first = true;
                for (Map.Entry<String, MessageArgument> entry : message.arguments().asMap().entrySet()) {
                    if (!first) {
                        text.append(',');
                    }
                    first = false;
                    text.append(entry.getKey()).append('=').append(entry.getValue().value());
                }
                text.append(']');
            }
            return text.toString();
        }
    }

    /** Выполняет задачи сразу или отклоняет их. */
    public static final class Dispatcher implements TaskDispatcher {
        public TaskStatus status = TaskStatus.COMPLETED;
        public boolean throwOnExecute;
        public boolean run = true;
        public final List<ScheduledTask> deferred = new ArrayList<>();
        public final List<Duration> delays = new ArrayList<>();

        @Override
        public TaskTarget target() {
            throw new UnsupportedOperationException();
        }

        @Override
        public TaskHandle execute(ScheduledTask task) {
            if (throwOnExecute) {
                throw new IllegalStateException("scheduler closed");
            }
            if (run && status == TaskStatus.COMPLETED) {
                try {
                    task.run(null);
                } catch (Exception failure) {
                    throw new IllegalStateException(failure);
                }
            } else if (!run) {
                deferred.add(task);
            }
            return handle(status);
        }

        @Override
        public TaskHandle schedule(Duration delay, ScheduledTask task) {
            delays.add(delay);
            return execute(task);
        }

        @Override
        public TaskHandle repeat(Duration initialDelay, Duration interval, ScheduledTask task) {
            throw new UnsupportedOperationException();
        }

        private static TaskHandle handle(TaskStatus status) {
            UUID id = UUID.randomUUID();
            return new TaskHandle() {
                @Override
                public UUID id() {
                    return id;
                }

                @Override
                public TaskTarget target() {
                    throw new UnsupportedOperationException();
                }

                @Override
                public TaskStatus status() {
                    return status;
                }

                @Override
                public Optional<GCoreProblem> problem() {
                    return Optional.empty();
                }

                @Override
                public boolean cancel() {
                    return false;
                }
            };
        }
    }
}
