// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.mix;

import java.util.Objects;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;

/**
 * Снимок выбора в меню: слот инвентаря игрока (0–35 или 40 — вторая рука), прочитанное зелье
 * и количество в стаке. Перед смешиванием слот перечитывается и сравнивается со снимком.
 */
public final class MixSelection {
    public static final int OFF_HAND_SLOT = 40;

    private final int slot;
    private final RawPotion potion;
    private final int amount;

    public MixSelection(int slot, RawPotion potion, int amount) {
        if (!validSlot(slot)) {
            throw new IllegalArgumentException("invalid player slot: " + slot);
        }
        if (amount < 1) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
        this.slot = slot;
        this.potion = Objects.requireNonNull(potion, "potion");
        this.amount = amount;
    }

    public static boolean validSlot(int slot) {
        return (slot >= 0 && slot < 36) || slot == OFF_HAND_SLOT;
    }

    public int slot() {
        return slot;
    }

    public RawPotion potion() {
        return potion;
    }

    public int amount() {
        return amount;
    }
}
