// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.gortex.gmcplugins.alchemist.paper.gui.MenuTestSupport.base;
import static xyz.gortex.gmcplugins.alchemist.paper.gui.MenuTestSupport.click;
import static xyz.gortex.gmcplugins.alchemist.paper.gui.MenuTestSupport.lore;
import static xyz.gortex.gmcplugins.alchemist.paper.gui.MenuTestSupport.name;
import static xyz.gortex.gmcplugins.alchemist.paper.gui.MenuTestSupport.put;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.RejectReason;
import xyz.gortex.gmcplugins.alchemist.paper.CoreFakes;
import xyz.gortex.gmcplugins.alchemist.paper.Fakes;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.config.CostSourceType;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;
import xyz.gortex.gmcplugins.alchemist.paper.potion.EffectNames;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;
import xyz.gortex.gmcplugins.core.gui.GuiScreen;
import xyz.gortex.gmcplugins.core.gui.GuiUpdate;
import xyz.gortex.gmcplugins.core.scheduler.TaskStatus;

class AlchemistMenuTest {
    private MenuTestSupport.Environment environment;
    private AlchemistMenu menu;
    private Fakes.FakePlayer player;

    @BeforeAll
    static void registerEffectTypes() {
        Fakes.registerEffectTypes();
    }

    @BeforeEach
    void setUp() {
        environment = new MenuTestSupport.Environment();
        player = environment.player;
        player.level = 10;
        menu = new AlchemistMenu(player.id, environment, Logger.getAnonymousLogger());
    }

    private GuiScreen open() {
        return menu.open(player.proxy, environment.settings);
    }

    private static GuiScreen replaced(GuiUpdate update) {
        assertEquals(GuiUpdate.Type.REPLACE, update.type());
        return update.screen().get();
    }

    private void standardInventory() {
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        put(player, 2, base("POTION", "POISON"), 1);
        put(player, 5, new xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion("POTION", "AWKWARD", false, false,
                java.util.Collections.singletonList(new xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion.RawEffect(
                        Fakes.MODDED_EFFECT, 0, 200, false, true, true)), null, null), 1);
        put(player, 40, base("SPLASH_POTION", "REGEN"), 1);
    }

    @Test
    void showsInventoryPotionsWithReasons() {
        standardInventory();
        GuiScreen screen = open();
        assertEquals(54, screen.size());
        assertEquals("menu.title", screen.title().key().value());
        assertEquals("minecraft:potion", screen.elements().get(0).item().material());
        assertTrue(lore(screen, 0).contains("menu.select"));
        assertTrue(lore(screen, 0).contains("menu.slot.hotbar[slot=1]"));
        assertEquals(MenuRenderer.UNAVAILABLE, screen.elements().get(2).item().material());
        assertTrue(lore(screen, 2).contains("reason.blocked-effect[effects=effect-name.poison]"));
        assertEquals(MenuRenderer.UNAVAILABLE, screen.elements().get(3).item().material());
        assertTrue(lore(screen, 3).contains("reason.unsupported"));
        assertEquals("minecraft:splash_potion", screen.elements().get(4).item().material());
        assertTrue(lore(screen, 4).contains("menu.slot.off-hand"));
        assertFalse(screen.elements().containsKey(5));
        assertEquals("menu.empty.first", name(screen, MenuRenderer.FIRST));
        assertEquals("menu.preview.none", name(screen, MenuRenderer.PREVIEW));
        assertEquals(Arrays.asList("menu.price.pending"), lore(screen, MenuRenderer.PRICE));
        assertEquals("menu.mix.unavailable", name(screen, MenuRenderer.MIX));
        assertEquals("menu.status.hint", name(screen, MenuRenderer.STATUS));
        assertFalse(screen.elements().containsKey(MenuRenderer.NEXT_PAGE) && screen.elements()
                .get(MenuRenderer.NEXT_PAGE).action().isPresent());
    }

    @Test
    void selectsTwoPotionsAndMixesOnce() {
        standardInventory();
        GuiScreen screen = replaced(click(open(), 0, 0));
        assertTrue(screen.elements().get(0).item().glint());
        assertEquals("menu.potion.potion", name(screen, MenuRenderer.FIRST));
        assertEquals(GuiUpdate.Type.NO_CHANGE, click(screen, 1, 0).type());

        screen = replaced(click(screen, 1, 1));
        assertEquals("menu.preview.title", name(screen, MenuRenderer.PREVIEW));
        assertEquals(Arrays.asList("menu.effect[name=effect-name.speed,level=I,duration=3:00]",
                "menu.effect[name=effect-name.strength,level=I,duration=3:00]"), lore(screen, MenuRenderer.PREVIEW));
        assertEquals(Arrays.asList("menu.price.levels[amount=3]"), lore(screen, MenuRenderer.PRICE));
        assertEquals("menu.mix", name(screen, MenuRenderer.MIX));

        screen = replaced(click(screen, MenuRenderer.MIX, 2));
        assertEquals(1, environment.mixes);
        assertEquals(7, player.level);
        assertEquals(Integer.valueOf(PotionCodec.MARKER_VERSION),
                MenuTestSupport.ITEMS.read(player.inventory.slots[0]).get().markerVersion());
        assertNull(player.inventory.slots[1]);
        assertEquals("status.mixed", name(screen, MenuRenderer.STATUS));
        assertEquals("menu.empty.first", name(screen, MenuRenderer.FIRST));
        assertTrue(lore(screen, 0).contains("reason.already-mixed[effects=]"));
        assertEquals("result.name", player.inventory.slots[0].getItemMeta().getDisplayName());

        assertEquals(GuiUpdate.Type.NO_CHANGE, click(screen, MenuRenderer.MIX, 2).type());
        assertEquals(1, environment.mixes);
    }

    @Test
    void togglesAndReplacesSelection() {
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        put(player, 2, base("POTION", "REGEN"), 1);
        GuiScreen screen = replaced(click(open(), 0, 0));
        screen = replaced(click(screen, 1, 1));
        screen = replaced(click(screen, 2, 2));
        assertEquals(2, menu.state().second().get().slot());
        screen = replaced(click(screen, MenuRenderer.FIRST, 3));
        assertEquals(2, menu.state().first().get().slot());
        assertFalse(menu.state().second().isPresent());
        screen = replaced(click(screen, 2, 4));
        assertFalse(menu.state().first().isPresent());
        assertEquals("menu.empty.second", name(screen, MenuRenderer.SECOND));
    }

    @Test
    void unavailablePotionShowsReason() {
        standardInventory();
        GuiScreen screen = replaced(click(open(), 2, 0));
        assertEquals("reason.blocked-effect[effects=effect-name.poison]", name(screen, MenuRenderer.STATUS));
        screen = replaced(click(screen, 3, 1));
        assertEquals("reason.unsupported", name(screen, MenuRenderer.STATUS));
        assertFalse(menu.state().first().isPresent());
    }

    @Test
    void changedItemsDropSelection() {
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        GuiScreen screen = replaced(click(open(), 0, 0));
        put(player, 0, base("POTION", "REGEN"), 1);
        screen = replaced(click(screen, MenuRenderer.FIRST, 1));
        assertEquals("status.selection-changed", name(screen, MenuRenderer.STATUS));
        assertFalse(menu.state().first().isPresent());

        screen = replaced(click(screen, 0, 2));
        put(player, 0, base("POTION", "SPEED"), 2);
        screen = replaced(click(screen, 1, 3));
        assertEquals(1, menu.state().first().get().slot());
        assertFalse(menu.state().second().isPresent());
    }

    @Test
    void mixButtonExplainsWhyNot() {
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("SPLASH_POTION", "STRENGTH"), 1);
        GuiScreen screen = replaced(click(open(), MenuRenderer.MIX, 0));
        assertEquals("status.select-two", name(screen, MenuRenderer.STATUS));
        screen = replaced(click(screen, 0, 1));
        screen = replaced(click(screen, 1, 2));
        assertEquals("menu.preview.rejected", name(screen, MenuRenderer.PREVIEW));
        screen = replaced(click(screen, MenuRenderer.MIX, 3));
        assertEquals("reason.form-mismatch[effects=]", name(screen, MenuRenderer.STATUS));
        assertEquals(0, environment.mixes);
    }

    @Test
    void failedMixKeepsSelection() {
        player.level = 0;
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        GuiScreen screen = replaced(click(replaced(click(open(), 0, 0)), 1, 1));
        screen = replaced(click(screen, MenuRenderer.MIX, 2));
        assertEquals("reason.cannot-pay[effects=]", name(screen, MenuRenderer.STATUS));
        assertTrue(menu.state().second().isPresent());
    }

    @Test
    void economyMissingDisablesMixUnlessBypassed() {
        AlchemistSettings defaults = MenuTestSupport.defaults();
        environment.settings = new AlchemistSettings(defaults.rules(), PriceFormula.FREE,
                EnumSet.of(CostSourceType.VAULT));
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        GuiScreen screen = replaced(click(replaced(click(open(), 0, 0)), 1, 1));
        assertEquals("menu.mix.unavailable", name(screen, MenuRenderer.MIX));
        assertTrue(lore(screen, MenuRenderer.PRICE).contains("reason.economy-unavailable[effects=]"));
        screen = replaced(click(screen, MenuRenderer.MIX, 2));
        assertEquals("reason.economy-unavailable[effects=]", name(screen, MenuRenderer.STATUS));
        assertEquals(0, environment.mixes);

        environment.bypass = true;
        screen = replaced(click(screen, MenuRenderer.MIX, 3));
        assertEquals("status.mixed", name(screen, MenuRenderer.STATUS));
        assertEquals(10, player.level);
    }

    @Test
    void pagesHoldThirtySevenPotions() {
        for (int slot = 0; slot < 36; slot++) {
            put(player, slot, base("POTION", "SPEED"), 1);
        }
        put(player, 40, base("POTION", "STRENGTH"), 1);
        GuiScreen screen = open();
        assertEquals("menu.page.next[page=2,pages=2]", name(screen, MenuRenderer.NEXT_PAGE));
        assertFalse(screen.elements().get(MenuRenderer.PREVIOUS_PAGE).action().isPresent());
        screen = replaced(click(screen, MenuRenderer.NEXT_PAGE, 0));
        assertEquals("minecraft:potion", screen.elements().get(0).item().material());
        assertFalse(screen.elements().containsKey(1));
        assertTrue(lore(screen, 0).contains("menu.slot.off-hand"));
        assertEquals("menu.page.previous[page=1,pages=2]", name(screen, MenuRenderer.PREVIOUS_PAGE));
        screen = replaced(click(screen, MenuRenderer.PREVIOUS_PAGE, 1));
        assertEquals(0, menu.state().page());
    }

    @Test
    void stackShowsAmount() {
        put(player, 9, base("LINGERING_POTION", "SPEED"), 3);
        GuiScreen screen = open();
        assertEquals(3, screen.elements().get(0).item().amount());
        assertTrue(lore(screen, 0).contains("menu.stack[amount=3]"));
        assertTrue(lore(screen, 0).contains("menu.slot.inventory[slot=1]"));
    }

    @Test
    void closeAndUnavailableEnvironmentCloseMenu() {
        put(player, 0, base("POTION", "SPEED"), 1);
        GuiScreen screen = open();
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, MenuRenderer.CLOSE, 0).type());
        assertEquals(GuiUpdate.Type.NO_CHANGE, click(screen, MenuRenderer.CLOSE, 0).type());

        environment.online = false;
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, 0, 1).type());
        environment.online = true;
        environment.loaded = false;
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, 0, 2).type());
        environment.loaded = true;
        environment.dispatcher.status = TaskStatus.REJECTED;
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, 0, 3).type());
        environment.dispatcher.status = TaskStatus.COMPLETED;
        environment.dispatcher.throwOnExecute = true;
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, 0, 4).type());
    }

    @Test
    void failingActionClosesMenu() {
        put(player, 0, base("POTION", "SPEED"), 1);
        put(player, 1, base("POTION", "STRENGTH"), 1);
        environment.throwOnMix = true;
        GuiScreen screen = replaced(click(replaced(click(open(), 0, 0)), 1, 1));
        assertEquals(GuiUpdate.Type.CLOSE, click(screen, MenuRenderer.MIX, 2).type());
    }

    @Test
    void deferredActionCompletesOnMainThread() {
        put(player, 0, base("POTION", "SPEED"), 1);
        GuiScreen screen = open();
        environment.dispatcher.run = false;
        environment.dispatcher.status = TaskStatus.SCHEDULED;
        java.util.concurrent.CompletableFuture<GuiUpdate> update = screen.elements().get(0).action().get()
                .handle(xyz.gortex.gmcplugins.core.gui.GuiInteraction.of(java.util.UUID.randomUUID(), 0,
                        xyz.gortex.gmcplugins.core.gui.GuiSubject.of(player.id, "Alchemist"), 0,
                        xyz.gortex.gmcplugins.core.gui.GuiClickType.LEFT)).toCompletableFuture();
        assertFalse(update.isDone());
        try {
            environment.dispatcher.deferred.get(0).run(null);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
        assertSame(GuiUpdate.Type.REPLACE, update.join().type());
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyKeyExistsInBundledLocale() {
        Map<String, Object> locale = CoreFakes.resourceMap("galchemist/ru_RU.yml");
        standardInventory();
        put(player, 9, base("POTION", "SPEED"), 2);
        GuiScreen screen = open();
        java.util.List<String> keys = new java.util.ArrayList<>(MenuTestSupport.keys(screen));
        screen = replaced(click(screen, 0, 0));
        screen = replaced(click(screen, 1, 1));
        keys.addAll(MenuTestSupport.keys(screen));
        keys.addAll(MenuTestSupport.keys(replaced(click(screen, MenuRenderer.MIX, 2))));
        for (RejectReason reason : RejectReason.values()) {
            keys.add(Reasons.key(reason));
        }
        for (MixFailReason reason : MixFailReason.values()) {
            keys.add(Reasons.key(reason));
        }
        for (String name : new String[] {"SPEED", "SLOW", "FAST_DIGGING", "SLOW_DIGGING", "INCREASE_DAMAGE",
                "HEAL", "HARM", "JUMP", "CONFUSION", "REGENERATION", "DAMAGE_RESISTANCE", "FIRE_RESISTANCE",
                "WATER_BREATHING", "INVISIBILITY", "BLINDNESS", "NIGHT_VISION", "HUNGER", "WEAKNESS", "POISON",
                "WITHER", "HEALTH_BOOST", "ABSORPTION", "SATURATION", "GLOWING", "LEVITATION", "LUCK", "UNLUCK",
                "SLOW_FALLING", "CONDUIT_POWER", "DOLPHINS_GRACE", "BAD_OMEN", "HERO_OF_THE_VILLAGE"}) {
            EffectKey key = EffectNames.key(name).get();
            keys.add("effect-name." + key.path());
        }
        assertEquals(32, EffectNames.size());
        java.util.Collections.addAll(keys, "menu.page.next", "menu.page.previous", "menu.price.points",
                "menu.price.item", "menu.price.money", "menu.price.free", "menu.price.bypass",
                "menu.effect.instant", "status.select-two", "status.selection-changed", "result.name",
                "menu.preview.rejected", "command.player-only", "command.not-ready", "command.open-failed",
                "command.economy-missing", "command.reload.applied", "command.reload.rejected",
                "command.reload.failed");
        for (String key : keys) {
            assertTrue(locale.containsKey(key), "missing locale key " + key);
            assertTrue(key.matches("[a-z0-9][a-z0-9._-]{0,63}"), key);
        }
    }
}
