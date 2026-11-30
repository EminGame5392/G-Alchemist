// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.paper.Fakes;

class BukkitPotionItemsTest {

    @BeforeAll
    static void registerEffectTypes() {
        Fakes.registerEffectTypes();
    }

    private static BukkitPotionItems items() {
        return new BukkitPotionItems(Fakes.MARKER, Fakes.FakeItem::new);
    }

    @Test
    void writesAndReadsResult() {
        RawPotion raw = new RawPotion("SPLASH_POTION", "UNCRAFTABLE", false, false, Arrays.asList(
                new RawPotion.RawEffect("SPEED", 1, 3600, false, true, true),
                new RawPotion.RawEffect("DAMAGE_RESISTANCE", 0, 400, true, false, false)), 0x7F007F, 1);
        ItemStack item = items().write(raw);
        assertEquals(Material.SPLASH_POTION, item.getType());
        assertEquals(raw, items().read(item).get());
    }

    @Test
    void readsBasePotionWithoutMarker() {
        ItemStack item = items().write(new RawPotion("POTION", "STRENGTH", true, false,
                Collections.<RawPotion.RawEffect>emptyList(), null, null));
        RawPotion read = items().read(item).get();
        assertEquals("STRENGTH", read.baseType());
        assertTrue(read.extended());
        assertEquals(null, read.color());
        assertEquals(null, read.markerVersion());
    }

    @Test
    void potionWithoutMetaIsWater() {
        RawPotion water = items().read(Fakes.plain(Material.LINGERING_POTION, 1)).get();
        assertEquals("LINGERING_POTION", water.material());
        assertEquals("WATER", water.baseType());
        assertTrue(PotionCodec.decode(water).get().effects().isEmpty());
    }

    @Test
    void ignoresNonPotions() {
        assertFalse(items().read(null).isPresent());
        assertFalse(items().read(new ItemStack(Material.STONE)).isPresent());
        Fakes.FakeItem wrongMeta = new Fakes.FakeItem(Material.POTION);
        wrongMeta.meta = (ItemMeta) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ItemMeta.class}, (proxy, method, args) -> null);
        assertFalse(items().read(wrongMeta).isPresent());
    }

    @Test
    void unknownEffectCannotBeWritten() {
        assertThrows(IllegalArgumentException.class, () -> items().write(new RawPotion("POTION", "UNCRAFTABLE",
                false, false, Collections.singletonList(new RawPotion.RawEffect("NOPE", 0, 20, false, true, true)),
                null, 1)));
    }

    @Test
    void publicConstructorUsesPlainItems() {
        new BukkitPotionItems(Fakes.MARKER);
        assertThrows(NullPointerException.class, () -> new BukkitPotionItems(null));
    }
}
