// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import xyz.gortex.gmcplugins.alchemist.common.EffectInstance;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.core.localization.LocaleContext;
import xyz.gortex.gmcplugins.core.localization.LocalizationService;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;
import xyz.gortex.gmcplugins.core.localization.MessageArgument;
import xyz.gortex.gmcplugins.core.localization.MessageArguments;
import xyz.gortex.gmcplugins.core.localization.MessageKey;

/**
 * Сообщения пакета {@code galchemist/ru_RU.yml}. Аргументы — только простой текст и числа:
 * имя эффекта подставляется заранее отрисованной строкой ключа {@code effect-name.*}.
 */
public final class Texts {
    public static final String NAMESPACE = "galchemist";
    /** Линия {@code legacy} G-Core использует фиксированную локаль сервера. */
    public static final LocaleContext SERVER_LOCALE = LocaleContext.of(null, null, new Locale("ru", "RU"), false);
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private final LocalizationService localization;

    public Texts(LocalizationService localization) {
        this.localization = Objects.requireNonNull(localization, "localization");
    }

    public static LocalizedMessage message(String key) {
        return LocalizedMessage.of(MessageKey.of(NAMESPACE, key), MessageArguments.empty());
    }

    /** @param pairs чередующиеся имя и значение; значение — строка или число */
    public static LocalizedMessage message(String key, Object... pairs) {
        if (pairs.length % 2 != 0) {
            throw new IllegalArgumentException("arguments must be name/value pairs");
        }
        Map<String, MessageArgument> arguments = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            Object value = pairs[i + 1];
            arguments.put((String) pairs[i], value instanceof Number
                    ? MessageArgument.number(new BigDecimal(value.toString()))
                    : MessageArgument.plainText(String.valueOf(value)));
        }
        return LocalizedMessage.of(MessageKey.of(NAMESPACE, key), MessageArguments.of(arguments));
    }

    /**
     * Строка описания эффекта: имя, уровень и длительность, которую эффект получит от предмета
     * этой формы (у lingering — четверть, как в ванилле; у мгновенных — без длительности).
     */
    public LocalizedMessage effectLine(PotionForm form, EffectInstance effect) {
        String name = effectName(effect.key());
        String level = level(effect.amplifier());
        return effect.instant()
                ? message("menu.effect.instant", "name", name, "level", level)
                : message("menu.effect", "name", name, "level", level,
                        "duration", duration(form.appliedTicks(effect.key(), effect.durationTicks())));
    }

    public List<LocalizedMessage> effectLines(PotionSnapshot potion) {
        List<LocalizedMessage> lines = new ArrayList<>();
        for (EffectInstance effect : potion.effects()) {
            lines.add(effectLine(potion.form(), effect));
        }
        return lines;
    }

    /** Имена эффектов через запятую для причин отказа. */
    public String effectNames(List<EffectKey> keys) {
        StringBuilder names = new StringBuilder();
        for (EffectKey key : keys) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(effectName(key));
        }
        return names.toString();
    }

    public String effectName(EffectKey key) {
        return plain(message("effect-name." + key.path()));
    }

    public String plain(LocalizedMessage message) {
        return localization.renderPlain(message, SERVER_LOCALE);
    }

    static String level(int amplifier) {
        return amplifier >= 0 && amplifier < ROMAN.length ? ROMAN[amplifier] : String.valueOf(amplifier + 1);
    }

    /** {@code m:ss} или {@code h:mm:ss}; тики округляются вниз до секунды. */
    static String duration(int ticks) {
        long seconds = Math.max(0, ticks) / 20L;
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long rest = seconds % 60L;
        return hours > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
                : String.format(Locale.ROOT, "%d:%02d", minutes, rest);
    }
}
