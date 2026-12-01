// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Списание предметов из 36 слотов хранения. Учитываются только простые предметы без meta:
 * переименованный или зачарованный предмет случайно не тратится.
 */
final class ItemCost implements CostSource {
    static final int STORAGE_SLOTS = 36;

    private final Map<Material, Integer> items;
    private final List<int[]> removed = new ArrayList<>();
    private final List<Material> removedTypes = new ArrayList<>();

    ItemCost(Map<Material, Integer> items) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        this.items = Collections.unmodifiableMap(new EnumMap<>(items));
    }

    @Override
    public boolean canPay(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (Map.Entry<Material, Integer> entry : items.entrySet()) {
            if (count(inventory, entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean charge(Player player) {
        if (!canPay(player)) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        for (Map.Entry<Material, Integer> entry : items.entrySet()) {
            int left = entry.getValue();
            for (int slot = 0; slot < STORAGE_SLOTS && left > 0; slot++) {
                ItemStack item = inventory.getItem(slot);
                if (!plain(item, entry.getKey())) {
                    continue;
                }
                int take = Math.min(left, item.getAmount());
                if (take == item.getAmount()) {
                    inventory.setItem(slot, null);
                } else {
                    ItemStack remainder = item.clone();
                    remainder.setAmount(item.getAmount() - take);
                    inventory.setItem(slot, remainder);
                }
                removed.add(new int[] {slot, take});
                removedTypes.add(entry.getKey());
                left -= take;
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean hasPartialCharge() {
        return !removed.isEmpty();
    }

    @Override
    public boolean refund(Player player) {
        PlayerInventory inventory = player.getInventory();
        boolean complete = true;
        for (int i = removed.size() - 1; i >= 0; i--) {
            int slot = removed.get(i)[0];
            int amount = removed.get(i)[1];
            Material type = removedTypes.get(i);
            try {
                ItemStack item = inventory.getItem(slot);
                if (item == null || item.getType() == Material.AIR) {
                    inventory.setItem(slot, new ItemStack(type, amount));
                } else if (plain(item, type) && item.getAmount() + amount <= item.getMaxStackSize()) {
                    ItemStack merged = item.clone();
                    merged.setAmount(item.getAmount() + amount);
                    inventory.setItem(slot, merged);
                } else {
                    complete &= inventory.addItem(new ItemStack(type, amount)).isEmpty();
                }
            } catch (RuntimeException failed) {
                complete = false;
            }
        }
        removed.clear();
        removedTypes.clear();
        return complete;
    }

    private static int count(PlayerInventory inventory, Material type) {
        int total = 0;
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (plain(item, type)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private static boolean plain(ItemStack item, Material type) {
        return item != null && item.getType() == type && !item.hasItemMeta();
    }

    @Override
    public String describe() {
        return "items=" + items;
    }
}
