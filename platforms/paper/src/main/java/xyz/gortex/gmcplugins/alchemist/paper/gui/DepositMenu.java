// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only
// gortex | https://g-world.fun

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.config.MenuLayout;
import xyz.gortex.gmcplugins.alchemist.paper.command.AlchemistCommand;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixResult;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;

public final class DepositMenu implements Listener, AutoCloseable {
    private final Plugin plugin;
    private final MenuEnvironment environment;
    private final BukkitPotionItems items;
    private final Supplier<MenuLayout> currentLayout;
    private final Transaction transaction;
    private final BukkitTask revisionCheck;
    private final Map<UUID, Session> opened = new HashMap<>();

    @FunctionalInterface
    public interface Transaction {
        MixResult execute(Player player, MixSelection first, MixSelection second,
                          AlchemistSettings settings, Session session, MixPrice displayed);
    }

    public DepositMenu(Plugin plugin, MenuEnvironment environment, BukkitPotionItems items,
                       Supplier<MenuLayout> currentLayout, Transaction transaction) {
        this.plugin = plugin;
        this.environment = environment;
        this.items = items;
        this.currentLayout = currentLayout;
        this.transaction = transaction;
        this.revisionCheck = plugin.getServer().getScheduler().runTaskTimer(plugin, this::closeStaleMenus, 1L, 10L);
    }

    public void open(Player player, MenuLayout layout) {
        Session session = new Session(player.getUniqueId(), layout);
        session.inventory = plugin.getServer().createInventory(session, 9, layout.title());
        ItemStack pane = icon(layout.fill(), " ", java.util.Collections.emptyList());
        for (int slot = 0; slot < 9; slot++) {
            if (!layout.input(slot) && slot != layout.mix()) {
                session.inventory.setItem(slot, pane.clone());
            }
        }
        render(player, session);
        player.openInventory(session.inventory);
        if (session.active(player)) { opened.put(session.owner, session); }
    }

    @EventHandler(ignoreCancelled = true)
    public void click(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) { return; }
        Player player = (Player) event.getWhoClicked();
        Session session = session(player, event.getView().getTopInventory());
        if (session == null) { return; }
        int slot = event.getRawSlot();
        if (slot >= session.inventory.getSize()) {
            if (event.isShiftClick() || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (slot < 0 || session.closed || session.pending ||
                (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)) {
            return;
        }
        if (slot == session.layout.mix()) {
            session.pending = true;
            plugin.getServer().getScheduler().runTask(plugin, () -> mix(player, session));
        } else if (session.layout.input(slot)) {
            transfer(player, session, slot);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Session
                && event.getRawSlots().stream().anyMatch(slot -> slot < 9)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void closed(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player) {
            Player player = (Player) event.getPlayer();
            discard(player, session(player, event.getInventory()));
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        closePlayer(event.getPlayer());
    }

    private void transfer(Player player, Session session, int slot) {
        if (stale(session) || !player.hasPermission(AlchemistCommand.USE)) { return; }
        ItemStack cursor = player.getItemOnCursor();
        ItemStack previous = session.inventory.getItem(slot);
        if (empty(cursor)) {
            if (previous == null) { return; }
            session.inventory.clear(slot);
            player.setItemOnCursor(previous);
        } else {
            Optional<AlchemistSettings> settings = environment.settings();
            Optional<PotionSnapshot> potion = items.read(cursor).flatMap(PotionCodec::decode);
            if (cursor.getAmount() != 1 || !potion.isPresent() || !settings.isPresent()
                    || settings.get().rules().checkInput(potion.get()).isPresent()) {
                player.sendMessage("Сюда можно положить одно подходящее зелье.");
                return;
            }
            session.inventory.setItem(slot, cursor.clone());
            player.setItemOnCursor(previous == null ? new ItemStack(Material.AIR) : previous);
        }
        session.confirmed = null;
        render(player, session);
    }

    private void mix(Player player, Session session) {
        try {
            if (!session.active(player)) { return; }
            Optional<AlchemistSettings> settings = environment.settings();
            Optional<MixSelection> first = selection(session, session.layout.first());
            Optional<MixSelection> second = selection(session, session.layout.second());
            if (!settings.isPresent() || !first.isPresent() || !second.isPresent() || session.displayed == null) {
                render(player, session);
                return;
            }
            if (settings.get() != session.renderedSettings || currentLayout.get() != session.layout) {
                closePlayer(player);
                return;
            }
            MixResult result = transaction.execute(player, first.get(), second.get(), settings.get(), session,
                    session.displayed);
            if (!session.active(player)) { return; }
            if (result.succeeded()) {
                session.confirmed = null;
                player.sendMessage(environment.texts().plain(Texts.message("status.mixed")));
            } else if (!session.priceChanged) {
                player.sendMessage(environment.texts().plain(Reasons.message(result.reason().get(), result.effects(),
                        environment.texts())));
            }
            render(player, session);
        } finally {
            session.pending = false;
        }
    }

    public boolean confirmPrice(Player player, Session session, MixPrice displayed, MixPrice actual) {
        session.priceChanged = !displayed.equals(actual);
        if (session.priceChanged) {
            session.confirmed = actual;
            player.sendMessage("Цена изменилась. Проверь её на кнопке и подтверди ещё раз.");
        }
        return !session.priceChanged;
    }

    private Optional<MixSelection> selection(Session session, int slot) {
        ItemStack item = session.inventory.getItem(slot);
        return item == null || item.getAmount() != 1 ? Optional.empty()
                : items.read(item).map(raw -> new MixSelection(slot, raw, item.getAmount()));
    }

    private void render(Player player, Session session) {
        Texts texts = environment.texts();
        List<String> lore = new ArrayList<>();
        AlchemistSettings settings = environment.settings().orElse(null);
        session.renderedSettings = settings;
        session.displayed = null;
        Optional<PotionSnapshot> first = items.read(session.inventory.getItem(session.layout.first()))
                .flatMap(PotionCodec::decode);
        Optional<PotionSnapshot> second = items.read(session.inventory.getItem(session.layout.second()))
                .flatMap(PotionCodec::decode);
        if (settings == null || !first.isPresent() || !second.isPresent()) {
            lore.add("Положи по одному зелью в пустые ячейки.");
        } else {
            MixOutcome outcome = settings.rules().mix(first.get(), second.get());
            if (outcome.isMixed()) {
                session.displayed = session.confirmed != null ? session.confirmed
                        : environment.bypass(player) ? MixPrice.FREE
                        : settings.price().priceFor(outcome.result().get().effects().size());
                MenuRenderer.priceLines(session.displayed).forEach(line -> lore.add(texts.plain(line)));
                if (settings.requiresEconomy() && !environment.economyAvailable() && !environment.bypass(player)) {
                    lore.add(texts.plain(Texts.message("command.economy-missing")));
                }
            } else {
                lore.add(texts.plain(Reasons.message(outcome, texts)));
            }
        }
        session.inventory.setItem(session.layout.mix(), icon(session.layout.buttonMaterial(), session.layout.button(), lore));
    }

    private static ItemStack icon(Material type, String name, List<String> lore) {
        ItemStack item = new ItemStack(type);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    private static Session session(Player player, Inventory inventory) {
        InventoryHolder holder = inventory.getHolder();
        return holder instanceof Session && ((Session) holder).owner.equals(player.getUniqueId())
                ? (Session) holder : null;
    }

    private void discard(Player player, Session session) {
        if (session == null || session.closed) { return; }
        session.closed = true;
        opened.remove(session.owner, session);
        for (int slot : new int[] {session.layout.first(), session.layout.second()}) {
            ItemStack stack = session.inventory.getItem(slot);
            session.inventory.clear(slot);
            if (empty(stack)) { continue; }
            for (ItemStack remainder : player.getInventory().addItem(stack).values()) {
                player.getWorld().dropItem(player.getLocation(), remainder, item -> item.setOwner(session.owner));
            }
        }
    }

    private void closePlayer(Player player) {
        Session session = session(player, player.getOpenInventory().getTopInventory());
        if (session != null) {
            discard(player, session);
            player.closeInventory();
        }
    }

    private boolean stale(Session session) {
        return currentLayout.get() != session.layout
                || environment.settings().orElse(null) != session.renderedSettings;
    }

    private void closeStaleMenus() {
        for (Session session : new ArrayList<>(opened.values())) {
            if (!stale(session)) { continue; }
            Player player = plugin.getServer().getPlayer(session.owner);
            if (player != null && session.active(player)) { closePlayer(player); }
        }
    }

    @Override
    public void close() {
        revisionCheck.cancel();
        for (Session session : new ArrayList<>(opened.values())) {
            Player player = plugin.getServer().getPlayer(session.owner);
            if (player == null) { continue; }
            if (session.active(player)) { closePlayer(player); }
            else { discard(player, session); }
        }
    }

    public static final class Session implements InventoryHolder {
        private final UUID owner;
        private final MenuLayout layout;
        private Inventory inventory;
        private AlchemistSettings renderedSettings;
        private MixPrice confirmed;
        private MixPrice displayed;
        private boolean closed;
        private boolean pending;
        private boolean priceChanged;

        Session(UUID owner, MenuLayout layout) {
            this.owner = owner;
            this.layout = layout;
        }

        public boolean active(Player player) {
            return !closed && player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == this;
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }
}
