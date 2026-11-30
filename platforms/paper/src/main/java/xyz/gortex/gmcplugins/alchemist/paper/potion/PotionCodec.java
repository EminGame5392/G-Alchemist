// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.potion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import xyz.gortex.gmcplugins.alchemist.common.EffectInstance;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.common.PotionSnapshot;
import xyz.gortex.gmcplugins.alchemist.common.VanillaPotionTable;

/** Преобразование {@link RawPotion} ↔ {@link PotionSnapshot}. */
public final class PotionCodec {
    /** Версия формата маркера {@code galchemist:mix}. */
    public static final int MARKER_VERSION = 1;
    /** База результата: без собственных эффектов и без поведения бутылки воды при броске. */
    static final String RESULT_BASE = "UNCRAFTABLE";

    private PotionCodec() {
    }

    /**
     * Читает зелье. Пусто, если это не зелье, база неизвестна 1.16 или есть неизвестный
     * custom effect (например, другого плагина). Такие предметы меню не предлагает.
     * Маркер любой версии, включая будущие, считается смесью.
     */
    public static Optional<PotionSnapshot> decode(RawPotion raw) {
        Optional<PotionForm> form = form(raw.material());
        if (!form.isPresent()) {
            return Optional.empty();
        }
        Optional<List<EffectInstance>> base = VanillaPotionTable.effects(raw.baseType(), raw.extended(),
                raw.upgraded());
        if (!base.isPresent()) {
            return Optional.empty();
        }
        List<EffectInstance> effects = new ArrayList<>(base.get());
        for (RawPotion.RawEffect effect : raw.customEffects()) {
            Optional<EffectKey> key = EffectNames.key(effect.type());
            if (!key.isPresent() || effect.amplifier() < 0 || effect.amplifier() > 255
                    || effect.durationTicks() < 1) {
                return Optional.empty();
            }
            // Custom effect lingering-предмета хранит длительность облака; внутри — длительность питья.
            effects.add(EffectInstance.of(key.get(), effect.amplifier(),
                    form.get().drinkTicks(key.get(), effect.durationTicks()),
                    effect.ambient(), effect.particles(), effect.icon()));
        }
        return Optional.of(PotionSnapshot.of(form.get(), effects, raw.color(), raw.markerVersion() != null));
    }

    /**
     * Результат смешивания: та же форма, база {@code UNCRAFTABLE}, все эффекты custom, маркер v1.
     * У lingering длительность custom effects — четверть длительности питья.
     *
     * @throws IllegalArgumentException если эффект не существует в Bukkit 1.16
     */
    public static RawPotion encodeResult(PotionSnapshot result) {
        List<RawPotion.RawEffect> effects = new ArrayList<>(result.effects().size());
        for (EffectInstance effect : result.effects()) {
            String name = EffectNames.bukkitName(effect.key())
                    .orElseThrow(() -> new IllegalArgumentException("no Bukkit 1.16 effect for " + effect.key()));
            // Облако lingering делит на 4 только базовые эффекты, custom — нет. Чтобы смесь действовала
            // как ванильное lingering-зелье, в предмет записывается четверть длительности питья.
            effects.add(new RawPotion.RawEffect(name, effect.amplifier(),
                    result.form().appliedTicks(effect.key(), effect.durationTicks()), effect.ambient(),
                    effect.particles(), effect.icon()));
        }
        Integer color = result.color().isPresent() ? result.color().getAsInt() : null;
        return new RawPotion(material(result.form()), RESULT_BASE, false, false, effects, color, MARKER_VERSION);
    }

    static Optional<PotionForm> form(String material) {
        if ("POTION".equals(material)) {
            return Optional.of(PotionForm.POTION);
        }
        if ("SPLASH_POTION".equals(material)) {
            return Optional.of(PotionForm.SPLASH);
        }
        if ("LINGERING_POTION".equals(material)) {
            return Optional.of(PotionForm.LINGERING);
        }
        return Optional.empty();
    }

    static String material(PotionForm form) {
        switch (form) {
            case SPLASH:
                return "SPLASH_POTION";
            case LINGERING:
                return "LINGERING_POTION";
            default:
                return "POTION";
        }
    }
}
