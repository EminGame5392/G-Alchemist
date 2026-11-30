// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.cost;

/**
 * Ванильные формулы опыта Java Edition 1.16. Bukkit {@code getTotalExperience()} не отражает
 * текущий опыт после трат на зачарование, поэтому очки считаются из уровня и прогресса.
 */
public final class ExperienceMath {
    private ExperienceMath() {
    }

    /** Очки, нужные для перехода с уровня {@code level} на следующий. */
    public static int pointsToNext(int level) {
        if (level <= 15) {
            return 2 * level + 7;
        }
        if (level <= 30) {
            return 5 * level - 38;
        }
        return 9 * level - 158;
    }

    /** Очки, накопленные к началу уровня {@code level}. */
    public static long pointsAtLevel(int level) {
        long l = level;
        if (level <= 16) {
            return l * l + 6 * l;
        }
        if (level <= 31) {
            return (5 * l * l - 81 * l + 720) / 2;
        }
        return (9 * l * l - 325 * l + 4440) / 2;
    }

    /** Текущие очки игрока: уровень и доля прогресса {@code exp} в диапазоне 0..1. */
    public static long totalPoints(int level, float exp) {
        float progress = Math.max(0f, Math.min(1f, exp));
        return pointsAtLevel(level) + Math.round(progress * pointsToNext(level));
    }

    /** Уровень и прогресс для заданного числа очков. */
    public static State fromPoints(long points) {
        if (points < 0) {
            throw new IllegalArgumentException("points must not be negative: " + points);
        }
        int level = 0;
        while (level < 21863 && pointsAtLevel(level + 1) <= points) {
            level++;
        }
        long rest = points - pointsAtLevel(level);
        return new State(level, Math.min(1f, rest / (float) pointsToNext(level)));
    }

    /** Уровень и прогресс опыта игрока. */
    public static final class State {
        private final int level;
        private final float exp;

        State(int level, float exp) {
            this.level = level;
            this.exp = exp;
        }

        public int level() {
            return level;
        }

        public float exp() {
            return exp;
        }
    }
}
