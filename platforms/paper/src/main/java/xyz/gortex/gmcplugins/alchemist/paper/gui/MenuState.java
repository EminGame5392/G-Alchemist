// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;

/**
 * Неизменяемое состояние меню: зелья, страница, выбранные слоты и строка статуса.
 * Новое состояние строится в главном потоке после каждого действия.
 */
public final class MenuState {
    public static final int PAGE_SIZE = 36;

    private final List<PotionEntry> entries;
    private final int page;
    private final PotionEntry first;
    private final PotionEntry second;
    private final LocalizedMessage status;

    private MenuState(List<PotionEntry> entries, int page, PotionEntry first, PotionEntry second,
                      LocalizedMessage status) {
        this.entries = Objects.requireNonNull(entries, "entries");
        this.page = Math.max(0, Math.min(page, pages(entries.size()) - 1));
        this.first = first;
        this.second = second;
        this.status = status;
    }

    public static MenuState initial(List<PotionEntry> entries) {
        return new MenuState(entries, 0, null, null, null);
    }

    public List<PotionEntry> entries() {
        return entries;
    }

    public int page() {
        return page;
    }

    public int pages() {
        return pages(entries.size());
    }

    public Optional<PotionEntry> first() {
        return Optional.ofNullable(first);
    }

    public Optional<PotionEntry> second() {
        return Optional.ofNullable(second);
    }

    public Optional<LocalizedMessage> status() {
        return Optional.ofNullable(status);
    }

    /** Зелья текущей страницы. */
    public List<PotionEntry> pageEntries() {
        int from = page * PAGE_SIZE;
        return entries.subList(from, Math.min(entries.size(), from + PAGE_SIZE));
    }

    public boolean selected(PotionEntry entry) {
        return entry.sameAs(first) || entry.sameAs(second);
    }

    public MenuState withPage(int value) {
        return new MenuState(entries, value, first, second, null);
    }

    public MenuState withStatus(LocalizedMessage value) {
        return new MenuState(entries, page, first, second, value);
    }

    /**
     * Выбор и снятие выбора. Повторный клик по выбранному зелью снимает выбор; третье
     * зелье заменяет второе. Неподходящее зелье не выбирается.
     */
    public MenuState toggle(PotionEntry entry) {
        if (!entry.selectable()) {
            return this;
        }
        if (entry.sameAs(first)) {
            return new MenuState(entries, page, second, null, null);
        }
        if (entry.sameAs(second)) {
            return new MenuState(entries, page, first, null, null);
        }
        if (first == null) {
            return new MenuState(entries, page, entry, second, null);
        }
        return new MenuState(entries, page, first, entry, null);
    }

    /**
     * Новый список зелий после повторного чтения инвентаря. Выбор сохраняется, только если
     * в слоте тот же предмет; иначе снимается, и {@code changed} становится статусом.
     */
    public MenuState refresh(List<PotionEntry> fresh, LocalizedMessage changed) {
        PotionEntry keptFirst = keep(first, fresh);
        PotionEntry keptSecond = keep(second, fresh);
        boolean lost = (first != null && keptFirst == null) || (second != null && keptSecond == null);
        if (keptFirst == null) {
            keptFirst = keptSecond;
            keptSecond = null;
        }
        return new MenuState(fresh, page, keptFirst, keptSecond, lost ? changed : status);
    }

    /** Сброс выбора после смешивания. */
    public MenuState cleared(List<PotionEntry> fresh, LocalizedMessage value) {
        return new MenuState(fresh, page, null, null, value);
    }

    private static PotionEntry keep(PotionEntry selected, List<PotionEntry> fresh) {
        if (selected == null) {
            return null;
        }
        for (PotionEntry entry : fresh) {
            if (entry.sameAs(selected)) {
                return entry.selectable() ? entry : null;
            }
        }
        return null;
    }

    private static int pages(int count) {
        return Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
    }
}
