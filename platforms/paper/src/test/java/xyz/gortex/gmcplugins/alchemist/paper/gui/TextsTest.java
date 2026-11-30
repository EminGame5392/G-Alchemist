// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.common.EffectInstance;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.CoreFakes;

class TextsTest {
    private static final Texts TEXTS = new Texts(new CoreFakes.Localization());

    private static List<String> lines(PotionForm form) {
        PotionSnapshot potion = PotionSnapshot.of(form, Arrays.asList(
                EffectInstance.vanilla(EffectKey.minecraft("speed"), 1, 3600),
                EffectInstance.vanilla(EffectKey.minecraft("instant_health"), 0, 1)), null, false);
        return TEXTS.effectLines(potion).stream().map(CoreFakes.Localization::render).collect(Collectors.toList());
    }

    @Test
    void lingeringShowsAppliedQuarterDuration() {
        assertEquals(Arrays.asList(
                "menu.effect.instant[name=effect-name.instant_health,level=I]",
                "menu.effect[name=effect-name.speed,level=II,duration=0:45]"),
                lines(PotionForm.LINGERING).stream().sorted().collect(Collectors.toList()));
        assertEquals(1, lines(PotionForm.SPLASH).stream().filter(line -> line.contains("duration=3:00")).count());
    }

    @Test
    void formatsLevelsAndDurations() {
        assertEquals("X", Texts.level(9));
        assertEquals("12", Texts.level(11));
        assertEquals("0:00", Texts.duration(-5));
        assertEquals("1:00:01", Texts.duration(72_020));
        assertThrows(IllegalArgumentException.class, () -> Texts.message("menu.effect", "name"));
    }
}
