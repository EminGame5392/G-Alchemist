// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import xyz.gortex.gmcplugins.alchemist.paper.Fakes;

/** Доступ тестов других пакетов к {@link BukkitPotionItems} на фейковых предметах. */
public final class TestPotionItems {
    private TestPotionItems() {
    }

    public static BukkitPotionItems create() {
        return new BukkitPotionItems(Fakes.MARKER, Fakes.FakeItem::new);
    }
}
