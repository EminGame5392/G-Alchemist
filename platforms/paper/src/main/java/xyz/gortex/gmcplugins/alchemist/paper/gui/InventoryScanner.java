// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;

/** Читает зелья из 36 слотов хранения и второй руки. Вызывается в главном потоке. */
public final class InventoryScanner {
    private final BukkitPotionItems items;

    public InventoryScanner(BukkitPotionItems items) {
        this.items = items;
    }

    public List<PotionEntry> scan(PlayerInventory inventory, MixRules rules) {
        List<PotionEntry> entries = new ArrayList<>();
        for (int slot = 0; slot < 36; slot++) {
            add(entries, inventory, slot, rules);
        }
        add(entries, inventory, MixSelection.OFF_HAND_SLOT, rules);
        return Collections.unmodifiableList(entries);
    }

    private void add(List<PotionEntry> entries, PlayerInventory inventory, int slot, MixRules rules) {
        ItemStack item = inventory.getItem(slot);
        if (item == null) {
            return;
        }
        Optional<RawPotion> raw = items.read(item);
        if (!raw.isPresent()) {
            return;
        }
        Optional<PotionSnapshot> snapshot = PotionCodec.decode(raw.get());
        MixOutcome rejection = snapshot.isPresent() ? rules.checkInput(snapshot.get()).orElse(null) : null;
        entries.add(new PotionEntry(slot, raw.get(), item.getAmount(), snapshot.orElse(null), rejection));
    }
}
