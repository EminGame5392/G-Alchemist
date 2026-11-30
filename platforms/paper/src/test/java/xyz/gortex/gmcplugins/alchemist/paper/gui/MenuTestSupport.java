// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import xyz.gortex.gmcplugins.alchemist.paper.CoreFakes;
import xyz.gortex.gmcplugins.alchemist.paper.Fakes;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.config.SettingsSchema;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixTransaction;
import xyz.gortex.gmcplugins.alchemist.paper.mix.ResultItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.RawPotion;
import xyz.gortex.gmcplugins.alchemist.paper.potion.TestPotionItems;
import xyz.gortex.gmcplugins.core.gui.GuiClickType;
import xyz.gortex.gmcplugins.core.gui.GuiInteraction;
import xyz.gortex.gmcplugins.core.gui.GuiScreen;
import xyz.gortex.gmcplugins.core.gui.GuiSubject;
import xyz.gortex.gmcplugins.core.gui.GuiUpdate;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;
import xyz.gortex.gmcplugins.core.scheduler.TaskDispatcher;

/** Общие фейки тестов меню: игрок, настройки по умолчанию и окружение с настоящей операцией. */
final class MenuTestSupport {
    static final BukkitPotionItems ITEMS = TestPotionItems.create();
    static final Texts TEXTS = new Texts(new CoreFakes.Localization());

    private MenuTestSupport() {
    }

    static AlchemistSettings defaults() {
        return SettingsSchema.schema().decode(CoreFakes.resourceNode("galchemist/settings.yml")).value().get();
    }

    static RawPotion base(String material, String type) {
        return new RawPotion(material, type, false, false, Collections.<RawPotion.RawEffect>emptyList(), null, null);
    }

    static void put(Fakes.FakePlayer player, int slot, RawPotion potion, int amount) {
        ItemStack item = ITEMS.write(potion);
        item.setAmount(amount);
        player.inventory.slots[slot] = item;
    }

    static GuiUpdate click(GuiScreen screen, int slot, long revision) {
        GuiInteraction interaction = GuiInteraction.of(UUID.randomUUID(), revision,
                GuiSubject.of(UUID.randomUUID(), "Alchemist"), slot, GuiClickType.LEFT);
        return screen.elements().get(slot).action().get().handle(interaction).toCompletableFuture().join();
    }

    static List<String> keys(GuiScreen screen) {
        List<String> keys = new ArrayList<>();
        keys.add(screen.title().key().value());
        screen.elements().values().forEach(element -> {
            element.item().displayName().ifPresent(name -> keys.add(name.key().value()));
            for (LocalizedMessage line : element.item().lore()) {
                keys.add(line.key().value());
            }
        });
        return keys;
    }

    static String name(GuiScreen screen, int slot) {
        return CoreFakes.Localization.render(screen.elements().get(slot).item().displayName().get());
    }

    static List<String> lore(GuiScreen screen, int slot) {
        List<String> lines = new ArrayList<>();
        for (LocalizedMessage line : screen.elements().get(slot).item().lore()) {
            lines.add(CoreFakes.Localization.render(line));
        }
        return lines;
    }

    /** Окружение меню: смешивание выполняет настоящий {@link MixTransaction}. */
    static final class Environment implements MenuEnvironment {
        final Fakes.FakePlayer player = new Fakes.FakePlayer();
        final CoreFakes.Dispatcher dispatcher = new CoreFakes.Dispatcher();
        AlchemistSettings settings = defaults();
        boolean online = true;
        boolean loaded = true;
        boolean economy;
        boolean bypass;
        int mixes;
        boolean throwOnMix;
        final Logger logger = Logger.getAnonymousLogger();

        @Override
        public Optional<Player> onlinePlayer(UUID playerId) {
            return online && playerId.equals(player.id) ? Optional.of(player.proxy) : Optional.<Player>empty();
        }

        @Override
        public TaskDispatcher dispatcher(UUID playerId) {
            return dispatcher;
        }

        @Override
        public Optional<AlchemistSettings> settings() {
            return loaded ? Optional.of(settings) : Optional.<AlchemistSettings>empty();
        }

        @Override
        public boolean economyAvailable() {
            return economy;
        }

        @Override
        public boolean bypass(Player value) {
            return bypass;
        }

        @Override
        public InventoryScanner scanner() {
            return new InventoryScanner(ITEMS);
        }

        @Override
        public Texts texts() {
            return TEXTS;
        }

        @Override
        public MixResult mix(Player value, MixSelection first, MixSelection second, AlchemistSettings current,
                             boolean free) {
            mixes++;
            if (throwOnMix) {
                throw new IllegalStateException("injected");
            }
            MixTransaction.Context context = new MixTransaction.Context(current.rules(), current.price(), free,
                    null, ITEMS, new ResultItems(ITEMS, TEXTS), event -> { }, logger);
            return new MixTransaction(value, first, second, context).execute();
        }
    }
}
