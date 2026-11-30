// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/**
 * Тонкий слой Bukkit: {@code ItemStack} ↔ {@link RawPotion}. Требует запущенного сервера
 * (item factory, реестр эффектов), поэтому проверяется на стенде, а логика — в {@link PotionCodec}.
 * Вызывается только в главном потоке.
 */
public final class BukkitPotionItems {
    private final NamespacedKey markerKey;
    private final Function<Material, ItemStack> itemFactory;

    /** @param markerKey ключ {@code galchemist:mix}: {@code new NamespacedKey(plugin, "mix")} */
    public BukkitPotionItems(NamespacedKey markerKey) {
        this(markerKey, ItemStack::new);
    }

    BukkitPotionItems(NamespacedKey markerKey, Function<Material, ItemStack> itemFactory) {
        this.markerKey = Objects.requireNonNull(markerKey, "markerKey");
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory");
    }

    public Optional<RawPotion> read(ItemStack item) {
        if (item == null || !PotionCodec.form(item.getType().name()).isPresent()) {
            return Optional.empty();
        }
        if (!item.hasItemMeta()) {
            // Зелье без meta — бутылка воды.
            return Optional.of(new RawPotion(item.getType().name(), "WATER", false, false,
                    new ArrayList<RawPotion.RawEffect>(), null, null));
        }
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof PotionMeta)) {
            return Optional.empty();
        }
        PotionMeta potion = (PotionMeta) meta;
        PotionData base = potion.getBasePotionData();
        List<RawPotion.RawEffect> effects = new ArrayList<>();
        for (PotionEffect effect : potion.getCustomEffects()) {
            effects.add(new RawPotion.RawEffect(effect.getType().getName(), effect.getAmplifier(),
                    effect.getDuration(), effect.isAmbient(), effect.hasParticles(), effect.hasIcon()));
        }
        Integer color = potion.hasColor() ? potion.getColor().asRGB() : null;
        Integer marker = potion.getPersistentDataContainer().get(markerKey, PersistentDataType.INTEGER);
        return Optional.of(new RawPotion(item.getType().name(), base.getType().name(), base.isExtended(),
                base.isUpgraded(), effects, color, marker));
    }

    /** Создаёт предмет результата. Имя и описание задаёт вызывающий код. */
    public ItemStack write(RawPotion raw) {
        ItemStack item = itemFactory.apply(Material.valueOf(raw.material()));
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setBasePotionData(new PotionData(PotionType.valueOf(raw.baseType()), raw.extended(), raw.upgraded()));
        for (RawPotion.RawEffect effect : raw.customEffects()) {
            PotionEffectType type = PotionEffectType.getByName(effect.type());
            if (type == null) {
                throw new IllegalArgumentException("unknown effect type: " + effect.type());
            }
            meta.addCustomEffect(new PotionEffect(type, effect.durationTicks(), effect.amplifier(), effect.ambient(),
                    effect.particles(), effect.icon()), true);
        }
        if (raw.color() != null) {
            meta.setColor(Color.fromRGB(raw.color()));
        }
        if (raw.markerVersion() != null) {
            meta.getPersistentDataContainer().set(markerKey, PersistentDataType.INTEGER, raw.markerVersion());
        }
        item.setItemMeta(meta);
        return item;
    }
}
