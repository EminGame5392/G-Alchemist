// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.Objects;
import java.util.Optional;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;

/**
 * Зелье из инвентаря игрока в момент отрисовки меню. Сам предмет остаётся у игрока (Р5):
 * запись хранит только слот, снимок для сравнения и результат проверки правил.
 */
public final class PotionEntry {
    private final int slot;
    private final RawPotion raw;
    private final int amount;
    private final PotionSnapshot snapshot;
    private final MixOutcome rejection;

    PotionEntry(int slot, RawPotion raw, int amount, PotionSnapshot snapshot, MixOutcome rejection) {
        this.slot = slot;
        this.raw = Objects.requireNonNull(raw, "raw");
        this.amount = amount;
        this.snapshot = snapshot;
        this.rejection = rejection;
    }

    public int slot() {
        return slot;
    }

    public RawPotion raw() {
        return raw;
    }

    public int amount() {
        return amount;
    }

    /** Пусто, если зелье не распознано (неизвестная база или чужой эффект). */
    public Optional<PotionSnapshot> snapshot() {
        return Optional.ofNullable(snapshot);
    }

    /** Отказ правил для одного входа; пусто — зелье можно выбрать. */
    public Optional<MixOutcome> rejection() {
        return Optional.ofNullable(rejection);
    }

    public boolean selectable() {
        return snapshot != null && rejection == null;
    }

    public MixSelection selection() {
        return new MixSelection(slot, raw, amount);
    }

    /** Тот же предмет в том же слоте: снимок и количество совпадают. */
    boolean sameAs(PotionEntry other) {
        return other != null && slot == other.slot && amount == other.amount && raw.equals(other.raw);
    }
}
