// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.mix;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.gui.Texts;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.alchemist.paper.potion.PotionCodec;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;

/**
 * Предмет результата: маркер, custom effects, цвет, имя и описание из локали.
 * G-Core на линии {@code legacy} отдаёт потребителю только простой текст, поэтому имя и lore
 * без MiniMessage-оформления.
 */
public final class ResultItems implements Function<PotionSnapshot, ItemStack> {
    private final BukkitPotionItems items;
    private final Texts texts;

    public ResultItems(BukkitPotionItems items, Texts texts) {
        this.items = items;
        this.texts = texts;
    }

    @Override
    public ItemStack apply(PotionSnapshot result) {
        ItemStack item = items.write(PotionCodec.encodeResult(result));
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(texts.plain(Texts.message("result.name")));
        List<String> lore = new ArrayList<>();
        for (LocalizedMessage line : texts.effectLines(result)) {
            lore.add(texts.plain(line));
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
