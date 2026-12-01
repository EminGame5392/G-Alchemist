// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/** Фейки Bukkit без сервера: предметы, PotionMeta, типы эффектов, игрок и инвентарь. */
public final class Fakes {
    public static final NamespacedKey MARKER = new NamespacedKey("galchemist", "mix");

    private Fakes() {
    }

    /** Регистрирует нужные тестам типы эффектов в глобальном реестре Bukkit (один раз). */
    public static void registerEffectTypes() {
        register(1, "SPEED");
        register(2, "SLOW");
        register(5, "INCREASE_DAMAGE");
        register(11, "DAMAGE_RESISTANCE");
        // Эффект стороннего плагина: Bukkit его знает, EffectNames — нет.
        register(30, MODDED_EFFECT);
    }

    public static final String MODDED_EFFECT = "MODDED_GLIDE";

    private static void register(int id, String name) {
        if (PotionEffectType.getByName(name) == null) {
            PotionEffectType.registerPotionEffectType(new FakeEffectType(id, name));
        }
    }

    /** Простой предмет без meta. */
    public static FakeItem plain(Material material, int amount) {
        FakeItem item = new FakeItem(material);
        item.meta = null;
        item.setAmount(amount);
        return item;
    }

    /** ItemStack с фейковой PotionMeta вместо item factory сервера. */
    public static final class FakeItem extends ItemStack {
        public ItemMeta meta;

        public FakeItem(Material material) {
            super(material);
            this.meta = potionMeta();
        }

        @Override
        public boolean hasItemMeta() {
            return meta != null;
        }

        @Override
        public ItemMeta getItemMeta() {
            return meta;
        }

        @Override
        public boolean setItemMeta(ItemMeta itemMeta) {
            this.meta = itemMeta;
            return true;
        }
    }

    public static PotionMeta potionMeta() {
        Map<NamespacedKey, Object> data = new HashMap<>();
        PersistentDataContainer container = (PersistentDataContainer) Proxy.newProxyInstance(
                Fakes.class.getClassLoader(), new Class<?>[] {PersistentDataContainer.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "get":
                            return data.get(args[0]);
                        case "set":
                            data.put((NamespacedKey) args[0], args[2]);
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
        Object[] state = {new PotionData(PotionType.WATER), null, null, null};
        List<PotionEffect> effects = new ArrayList<>();
        return (PotionMeta) Proxy.newProxyInstance(Fakes.class.getClassLoader(),
                new Class<?>[] {PotionMeta.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getBasePotionData":
                            return state[0];
                        case "setBasePotionData":
                            state[0] = args[0];
                            return null;
                        case "getCustomEffects":
                            return Collections.unmodifiableList(new ArrayList<>(effects));
                        case "addCustomEffect":
                            effects.add((PotionEffect) args[0]);
                            return true;
                        case "hasColor":
                            return state[1] != null;
                        case "getColor":
                            return state[1];
                        case "setColor":
                            state[1] = (Color) args[0];
                            return null;
                        case "getPersistentDataContainer":
                            return container;
                        case "setDisplayName":
                            state[2] = args[0];
                            return null;
                        case "getDisplayName":
                            return state[2];
                        case "setLore":
                            state[3] = args[0];
                            return null;
                        case "getLore":
                            return state[3];
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    /** Тип эффекта без сервера: имя и id. */
    public static final class FakeEffectType extends PotionEffectType {
        private final String name;

        FakeEffectType(int id, String name) {
            super(id);
            this.name = name;
        }

        @Override
        public double getDurationModifier() {
            return 1.0;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isInstant() {
            return false;
        }

        @Override
        public Color getColor() {
            return Color.WHITE;
        }
    }

    /** Инвентарь игрока: 36 слотов хранения, броня и вторая рука (индекс 40). */
    public static final class Inventory {
        public final ItemStack[] slots = new ItemStack[41];
        /** Номер вызова {@code setItem}, на котором бросить исключение; 0 — никогда. */
        public int failOnSetItem;
        public int failOnExtraSetItem;
        private int setItemCalls;
        public final PlayerInventory proxy = (PlayerInventory) Proxy.newProxyInstance(
                Fakes.class.getClassLoader(), new Class<?>[] {PlayerInventory.class}, (p, method, args) -> {
                    switch (method.getName()) {
                        case "getItem":
                            return slots[(Integer) args[0]];
                        case "setItem":
                            setItemCalls++;
                            if (setItemCalls == failOnSetItem || setItemCalls == failOnExtraSetItem) {
                                throw new IllegalStateException("injected setItem failure");
                            }
                            slots[(Integer) args[0]] = (ItemStack) args[1];
                            return null;
                        case "firstEmpty":
                            for (int i = 0; i < 36; i++) {
                                if (slots[i] == null) {
                                    return i;
                                }
                            }
                            return -1;
                        case "addItem":
                            HashMap<Integer, ItemStack> left = new HashMap<>();
                            ItemStack[] items = (ItemStack[]) args[0];
                            for (int i = 0; i < items.length; i++) {
                                int empty = -1;
                                for (int s = 0; s < 36 && empty < 0; s++) {
                                    if (slots[s] == null) {
                                        empty = s;
                                    }
                                }
                                if (empty < 0) {
                                    left.put(i, items[i]);
                                } else {
                                    slots[empty] = items[i];
                                }
                            }
                            return left;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    /** Игрок с уровнем, прогрессом опыта и инвентарём. */
    public static final class FakePlayer {
        public final UUID id = UUID.fromString("00000000-0000-0000-0000-000000000042");
        public final Inventory inventory = new Inventory();
        public int level;
        public float exp;
        public final java.util.Set<String> permissions = new java.util.HashSet<>();
        public final Player proxy = (Player) Proxy.newProxyInstance(Fakes.class.getClassLoader(),
                new Class<?>[] {Player.class}, (p, method, args) -> {
                    switch (method.getName()) {
                        case "getInventory":
                            return inventory.proxy;
                        case "getLevel":
                            return level;
                        case "setLevel":
                            level = (Integer) args[0];
                            return null;
                        case "getExp":
                            return exp;
                        case "setExp":
                            exp = (Float) args[0];
                            return null;
                        case "getName":
                            return "Alchemist";
                        case "getUniqueId":
                            return id;
                        case "hasPermission":
                            return permissions.contains(String.valueOf(args[0]));
                        case "hashCode":
                            return 42;
                        case "equals":
                            return p == args[0];
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
}
