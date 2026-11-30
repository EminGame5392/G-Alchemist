// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.gui;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Material;
import xyz.gortex.gmcplugins.alchemist.api.MixFailReason;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.MixOutcome;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.paper.config.AlchemistSettings;
import xyz.gortex.gmcplugins.alchemist.paper.mix.MixSelection;
import xyz.gortex.gmcplugins.core.gui.GuiAction;
import xyz.gortex.gmcplugins.core.gui.GuiElement;
import xyz.gortex.gmcplugins.core.gui.GuiScreen;
import xyz.gortex.gmcplugins.core.gui.ItemModel;
import xyz.gortex.gmcplugins.core.localization.LocalizedMessage;

/**
 * Экран 54 слота: ряды 1–4 — зелья страницы, ряд 5 — разделитель и страницы,
 * ряд 6 — выбранные зелья, предпросмотр, цена, статус, «Смешать» и «Закрыть».
 * Иконки — {@link ItemModel} без цвета зелья (ограничение Р5).
 */
public final class MenuRenderer {
    public static final String SCREEN_ID = "galchemist-menu";
    public static final int SIZE = 54;
    public static final int PREVIOUS_PAGE = 36;
    public static final int NEXT_PAGE = 44;
    public static final int FIRST = 45;
    public static final int SECOND = 46;
    public static final int PREVIEW = 48;
    public static final int PRICE = 49;
    public static final int STATUS = 50;
    public static final int MIX = 52;
    public static final int CLOSE = 53;
    static final String SEPARATOR = "minecraft:gray_stained_glass_pane";
    static final String UNAVAILABLE = "minecraft:gray_stained_glass_pane";
    static final String EMPTY = "minecraft:light_gray_stained_glass_pane";

    /** Действия меню; реализует {@link AlchemistMenu}. */
    public interface Actions {
        GuiAction potion(PotionEntry entry);

        GuiAction page(int page);

        GuiAction mix();

        GuiAction close();
    }

    /** Что нужно для отрисовки, кроме состояния. */
    public static final class View {
        final AlchemistSettings settings;
        final boolean bypass;
        final boolean economyAvailable;

        public View(AlchemistSettings settings, boolean bypass, boolean economyAvailable) {
            this.settings = settings;
            this.bypass = bypass;
            this.economyAvailable = economyAvailable;
        }

        /** Смешивание выключено: цена требует Vault, а экономики нет. */
        boolean economyMissing() {
            return settings.requiresEconomy() && !economyAvailable && !bypass;
        }
    }

    private final Texts texts;

    public MenuRenderer(Texts texts) {
        this.texts = texts;
    }

    public GuiScreen render(MenuState state, View view, Actions actions) {
        Map<Integer, GuiElement> elements = new LinkedHashMap<>();
        List<PotionEntry> page = state.pageEntries();
        for (int i = 0; i < page.size(); i++) {
            PotionEntry entry = page.get(i);
            elements.put(i, GuiElement.of(potionIcon(entry, state.selected(entry)), actions.potion(entry)));
        }
        for (int slot = 36; slot < 45; slot++) {
            elements.put(slot, GuiElement.of(plainIcon(SEPARATOR, Texts.message("menu.separator")), null));
        }
        if (state.page() > 0) {
            elements.put(PREVIOUS_PAGE, GuiElement.of(plainIcon("minecraft:arrow",
                    Texts.message("menu.page.previous", "page", state.page(), "pages", state.pages())),
                    actions.page(state.page() - 1)));
        }
        if (state.page() < state.pages() - 1) {
            elements.put(NEXT_PAGE, GuiElement.of(plainIcon("minecraft:arrow",
                    Texts.message("menu.page.next", "page", state.page() + 2, "pages", state.pages())),
                    actions.page(state.page() + 1)));
        }
        elements.put(FIRST, selectedIcon(state.first(), "menu.empty.first", actions));
        elements.put(SECOND, selectedIcon(state.second(), "menu.empty.second", actions));
        elements.put(47, GuiElement.of(plainIcon(SEPARATOR, Texts.message("menu.separator")), null));
        elements.put(51, GuiElement.of(plainIcon(SEPARATOR, Texts.message("menu.separator")), null));
        Optional<MixOutcome> outcome = preview(state, view.settings);
        elements.put(PREVIEW, GuiElement.of(previewIcon(outcome), null));
        elements.put(PRICE, GuiElement.of(priceIcon(outcome, view), null));
        elements.put(STATUS, GuiElement.of(statusIcon(state), null));
        boolean ready = outcome.isPresent() && outcome.get().isMixed() && !view.economyMissing();
        elements.put(MIX, GuiElement.of(ready
                ? icon("minecraft:brewing_stand", Texts.message("menu.mix"),
                        Collections.singletonList(Texts.message("menu.mix.lore")), true)
                : plainIcon("minecraft:gray_dye", Texts.message("menu.mix.unavailable")), actions.mix()));
        elements.put(CLOSE, GuiElement.of(plainIcon("minecraft:barrier", Texts.message("menu.close")),
                actions.close()));
        return GuiScreen.of(SCREEN_ID, SIZE, Texts.message("menu.title"), elements, null, null);
    }

    /** Результат правил для выбранной пары или пусто, если выбрано меньше двух. */
    public static Optional<MixOutcome> preview(MenuState state, AlchemistSettings settings) {
        if (!state.first().isPresent() || !state.second().isPresent()) {
            return Optional.empty();
        }
        PotionSnapshot first = state.first().get().snapshot().get();
        PotionSnapshot second = state.second().get().snapshot().get();
        return Optional.of(settings.rules().mix(first, second));
    }

    ItemModel potionIcon(PotionEntry entry, boolean selected) {
        String form = entry.raw().material().toLowerCase(Locale.ROOT);
        LocalizedMessage name = Texts.message("menu.potion." + form);
        List<LocalizedMessage> lore = new ArrayList<>();
        if (entry.snapshot().isPresent()) {
            lore.addAll(texts.effectLines(entry.snapshot().get()));
        }
        if (!entry.snapshot().isPresent()) {
            lore.add(Texts.message(Reasons.UNSUPPORTED));
        } else if (entry.rejection().isPresent()) {
            lore.add(Reasons.message(entry.rejection().get(), texts));
        }
        lore.add(slotLine(entry.slot()));
        if (entry.amount() > 1) {
            lore.add(Texts.message("menu.stack", "amount", entry.amount()));
        }
        if (selected) {
            lore.add(Texts.message("menu.selected"));
        } else if (entry.selectable()) {
            lore.add(Texts.message("menu.select"));
        }
        String material = entry.selectable() ? "minecraft:" + form : UNAVAILABLE;
        return ItemModel.of(material, Math.max(1, Math.min(64, entry.amount())), name, lore, selected, null);
    }

    private GuiElement selectedIcon(Optional<PotionEntry> entry, String emptyKey, Actions actions) {
        if (entry.isPresent()) {
            return GuiElement.of(potionIcon(entry.get(), true), actions.potion(entry.get()));
        }
        return GuiElement.of(icon(EMPTY, Texts.message(emptyKey),
                Collections.singletonList(Texts.message("menu.empty.hint")), false), null);
    }

    private ItemModel previewIcon(Optional<MixOutcome> outcome) {
        if (!outcome.isPresent()) {
            return plainIcon("minecraft:glass_bottle", Texts.message("menu.preview.none"));
        }
        if (!outcome.get().isMixed()) {
            return icon("minecraft:barrier", Texts.message("menu.preview.rejected"),
                    Collections.singletonList(Reasons.message(outcome.get(), texts)), false);
        }
        PotionSnapshot result = outcome.get().result().get();
        return icon(result.form().materialId(), Texts.message("menu.preview.title"),
                texts.effectLines(result), true);
    }

    private ItemModel priceIcon(Optional<MixOutcome> outcome, View view) {
        List<LocalizedMessage> lore = new ArrayList<>();
        if (view.bypass) {
            lore.add(Texts.message("menu.price.bypass"));
        } else if (outcome.isPresent() && outcome.get().isMixed()) {
            lore.addAll(priceLines(view.settings.price().priceFor(outcome.get().result().get().effects().size())));
        } else {
            lore.add(Texts.message("menu.price.pending"));
        }
        if (view.economyMissing()) {
            lore.add(Texts.message(Reasons.key(MixFailReason.ECONOMY_UNAVAILABLE), "effects", ""));
        }
        return icon("minecraft:gold_nugget", Texts.message("menu.price.title"), lore, false);
    }

    static List<LocalizedMessage> priceLines(MixPrice price) {
        List<LocalizedMessage> lines = new ArrayList<>();
        if (price.isFree()) {
            lines.add(Texts.message("menu.price.free"));
            return lines;
        }
        if (price.getExperienceLevels() > 0) {
            lines.add(Texts.message("menu.price.levels", "amount", price.getExperienceLevels()));
        }
        if (price.getExperiencePoints() > 0) {
            lines.add(Texts.message("menu.price.points", "amount", price.getExperiencePoints()));
        }
        for (Map.Entry<Material, Integer> item : price.getItems().entrySet()) {
            lines.add(Texts.message("menu.price.item", "item", item.getKey().getKey().toString(),
                    "amount", item.getValue()));
        }
        if (price.getMoney().compareTo(BigDecimal.ZERO) > 0) {
            lines.add(Texts.message("menu.price.money", "amount", price.getMoney().stripTrailingZeros().toPlainString()));
        }
        return lines;
    }

    private ItemModel statusIcon(MenuState state) {
        if (state.status().isPresent()) {
            return plainIcon("minecraft:book", state.status().get());
        }
        return icon("minecraft:book", Texts.message("menu.status.hint"),
                Collections.singletonList(Texts.message("menu.status.hint.lore")), false);
    }

    private static LocalizedMessage slotLine(int slot) {
        if (slot == MixSelection.OFF_HAND_SLOT) {
            return Texts.message("menu.slot.off-hand");
        }
        return slot < 9 ? Texts.message("menu.slot.hotbar", "slot", slot + 1)
                : Texts.message("menu.slot.inventory", "slot", slot - 8);
    }

    private static ItemModel plainIcon(String material, LocalizedMessage name) {
        return icon(material, name, Collections.<LocalizedMessage>emptyList(), false);
    }

    private static ItemModel icon(String material, LocalizedMessage name, List<LocalizedMessage> lore, boolean glint) {
        return ItemModel.of(material, 1, name, lore, glint, null);
    }
}
