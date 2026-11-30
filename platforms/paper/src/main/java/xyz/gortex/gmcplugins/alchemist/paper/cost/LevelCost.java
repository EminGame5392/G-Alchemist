// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import org.bukkit.entity.Player;

/** Списание уровней опыта; прогресс текущего уровня сохраняется, как у стола зачарования. */
final class LevelCost implements CostSource {
    private final int levels;

    LevelCost(int levels) {
        if (levels < 1) {
            throw new IllegalArgumentException("levels must be positive: " + levels);
        }
        this.levels = levels;
    }

    @Override
    public boolean canPay(Player player) {
        return player.getLevel() >= levels;
    }

    @Override
    public boolean charge(Player player) {
        if (!canPay(player)) {
            return false;
        }
        player.setLevel(player.getLevel() - levels);
        return true;
    }

    @Override
    public boolean refund(Player player) {
        player.setLevel(player.getLevel() + levels);
        return true;
    }

    @Override
    public String describe() {
        return "experience-levels=" + levels;
    }
}
