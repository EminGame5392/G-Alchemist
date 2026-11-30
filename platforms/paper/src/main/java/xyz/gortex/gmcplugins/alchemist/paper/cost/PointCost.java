// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

import org.bukkit.entity.Player;

/** Списание очков опыта по ванильной формуле с пересчётом уровня и прогресса. */
final class PointCost implements CostSource {
    private final int points;

    PointCost(int points) {
        if (points < 1) {
            throw new IllegalArgumentException("points must be positive: " + points);
        }
        this.points = points;
    }

    @Override
    public boolean canPay(Player player) {
        return ExperienceMath.totalPoints(player.getLevel(), player.getExp()) >= points;
    }

    @Override
    public boolean charge(Player player) {
        long total = ExperienceMath.totalPoints(player.getLevel(), player.getExp());
        if (total < points) {
            return false;
        }
        apply(player, total - points);
        return true;
    }

    @Override
    public boolean refund(Player player) {
        apply(player, ExperienceMath.totalPoints(player.getLevel(), player.getExp()) + points);
        return true;
    }

    private static void apply(Player player, long total) {
        ExperienceMath.State state = ExperienceMath.fromPoints(total);
        player.setLevel(state.level());
        player.setExp(state.exp());
    }

    @Override
    public String describe() {
        return "experience-points=" + points;
    }
}
