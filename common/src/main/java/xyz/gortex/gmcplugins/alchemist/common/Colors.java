// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.common;

import java.util.OptionalInt;

/** Цвет смеси: среднее RGB двух входов; если цвет есть у одного — его цвет. */
public final class Colors {
    private Colors() {
    }

    /** @return 0xRRGGBB или {@code null}, если цвета нет ни у одного входа */
    public static Integer blend(OptionalInt first, OptionalInt second) {
        if (!first.isPresent()) {
            return second.isPresent() ? second.getAsInt() : null;
        }
        if (!second.isPresent()) {
            return first.getAsInt();
        }
        int a = first.getAsInt();
        int b = second.getAsInt();
        int red = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF)) / 2;
        int green = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF)) / 2;
        int blue = ((a & 0xFF) + (b & 0xFF)) / 2;
        return (red << 16) | (green << 8) | blue;
    }
}
