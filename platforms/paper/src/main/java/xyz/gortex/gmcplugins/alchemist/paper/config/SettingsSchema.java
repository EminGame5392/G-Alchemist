// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.bukkit.Material;
import xyz.gortex.gmcplugins.alchemist.common.CostFormula;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MergeProfile;
import xyz.gortex.gmcplugins.alchemist.common.MixLimits;
import xyz.gortex.gmcplugins.alchemist.common.MixRules;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.paper.cost.PriceFormula;
import xyz.gortex.gmcplugins.alchemist.paper.potion.EffectNames;
import xyz.gortex.gmcplugins.core.config.ConfigCodec;
import xyz.gortex.gmcplugins.core.config.ConfigNode;
import xyz.gortex.gmcplugins.core.config.ConfigNodes;
import xyz.gortex.gmcplugins.core.config.ConfigValidation;
import xyz.gortex.gmcplugins.core.config.ConfigurationDefinition;
import xyz.gortex.gmcplugins.core.config.ConfigurationSchema;
import xyz.gortex.gmcplugins.core.config.Schemas;
import xyz.gortex.gmcplugins.core.result.GCoreProblem;
import xyz.gortex.gmcplugins.core.result.GCoreResult;

/**
 * Typed-схема {@code settings.yml} версии 1. Ключи описаны в {@code docs/public/configuration.md}.
 * Ошибка возвращается как {@link GCoreProblem} с кодом и полем, без исключений (дефект №9).
 */
public final class SettingsSchema {
    public static final String PLUGIN_ID = "galchemist";
    public static final String NAME = "settings";
    public static final int VERSION = 1;
    static final String ERROR_KEY = "galchemist.error.config";
    static final int MAX_COST = 1_000_000;
    static final BigDecimal MAX_MONEY = new BigDecimal("1000000000000");
    private static final Pattern MATERIAL = Pattern.compile("minecraft:[a-z0-9_]{1,64}");

    private SettingsSchema() {
    }

    public static ConfigurationDefinition<AlchemistSettings> definition() {
        return ConfigurationDefinition.of(PLUGIN_ID, NAME, VERSION, schema());
    }

    public static ConfigurationSchema<AlchemistSettings> schema() {
        ConfigurationSchema<Root> base = Schemas.object(Root::new)
                .optional("merge-profile", profile(), MergeProfile.MAX, (r, v) -> r.profile = v)
                .optional("allow-remix", Schemas.bool(), Boolean.FALSE, (r, v) -> r.allowRemix = v)
                .optional("forms", Schemas.set(form()), EnumSet.allOf(PotionForm.class), (r, v) -> r.forms = v)
                .optional("limits", limits(), MixLimits.CAUTIOUS, (r, v) -> r.limits = v)
                .optional("blocked-effects", Schemas.set(effect()), Collections.<EffectKey>emptySet(),
                        (r, v) -> r.blocked = v)
                .optional("incompatible", Schemas.list(Schemas.list(effect())),
                        Collections.<List<EffectKey>>emptyList(), (r, v) -> r.incompatible = v)
                .required("cost", cost(), (r, v) -> r.cost = v)
                .build(Function.identity());
        return derived(base, Root::finish);
    }

    private static ConfigurationSchema<MergeProfile> profile() {
        Map<String, MergeProfile> values = new LinkedHashMap<>();
        for (MergeProfile profile : MergeProfile.values()) {
            values.put(profile.configKey(), profile);
        }
        return Schemas.enumeration(values);
    }

    private static ConfigurationSchema<PotionForm> form() {
        Map<String, PotionForm> values = new LinkedHashMap<>();
        for (PotionForm form : PotionForm.values()) {
            values.put(form.configKey(), form);
        }
        return Schemas.enumeration(values);
    }

    private static ConfigurationSchema<CostSourceType> source() {
        Map<String, CostSourceType> values = new LinkedHashMap<>();
        for (CostSourceType type : CostSourceType.values()) {
            values.put(type.configKey(), type);
        }
        return Schemas.enumeration(values);
    }

    /** Эффект — namespaced ключ одного из 32 эффектов Java 1.16. */
    static ConfigurationSchema<EffectKey> effect() {
        return mapped(raw -> {
            try {
                EffectKey key = EffectKey.of(raw);
                return EffectNames.bukkitName(key).isPresent()
                        ? GCoreResult.success(key) : GCoreResult.<EffectKey>failure(problem("CONFIG_EFFECT_UNKNOWN", raw));
            } catch (IllegalArgumentException invalid) {
                return GCoreResult.failure(problem("CONFIG_EFFECT_UNKNOWN", raw));
            }
        });
    }

    /** Предмет — {@code minecraft:<id>} существующего предмета 1.16, не воздух и не legacy. */
    static ConfigurationSchema<Material> material() {
        return mapped(raw -> {
            Material material = MATERIAL.matcher(raw).matches()
                    ? Material.getMaterial(raw.substring("minecraft:".length()).toUpperCase(Locale.ROOT)) : null;
            return material != null && !material.isLegacy() && material.isItem() && !material.isAir()
                    ? GCoreResult.success(material) : GCoreResult.<Material>failure(problem("CONFIG_MATERIAL_UNKNOWN", raw));
        });
    }

    private static <T> ConfigurationSchema<T> mapped(Function<String, GCoreResult<T>> parser) {
        ConfigurationSchema<String> text = Schemas.string();
        return Schemas.custom(new ConfigCodec<T>() {
            @Override
            public GCoreResult<T> decode(ConfigNode node) {
                GCoreResult<String> raw = text.decode(node);
                return raw.isSuccess() ? parser.apply(raw.value().get().trim())
                        : GCoreResult.<T>failure(raw.problem().get());
            }

            @Override
            public ConfigNode encode(T value) {
                return ConfigNodes.scalar(String.valueOf(value));
            }
        }, value -> ConfigValidation.valid());
    }

    private static ConfigurationSchema<MixLimits> limits() {
        ConfigurationSchema<LimitsBuilder> base = Schemas.object(LimitsBuilder::new)
                .optional("max-amplifier", Schemas.integer(0, 127), MixLimits.CAUTIOUS.maxAmplifier(),
                        (b, v) -> b.amplifier = v)
                .optional("max-duration", Schemas.duration(), Duration.ofMillis(MixLimits.CAUTIOUS.maxDurationTicks() * 50L),
                        (b, v) -> b.duration = v)
                .optional("max-effects", Schemas.integer(1, EffectNames.size()), MixLimits.CAUTIOUS.maxEffects(),
                        (b, v) -> b.effects = v)
                .build(Function.identity());
        return derived(base, b -> {
            long ticks = (b.duration.toMillis() + 49L) / 50L;
            if (ticks < 1L || ticks > Integer.MAX_VALUE) {
                return GCoreResult.failure(problem("CONFIG_DURATION_OUT_OF_RANGE", "limits.max-duration"));
            }
            return GCoreResult.success(MixLimits.of(b.amplifier, (int) ticks, b.effects));
        });
    }

    private static ConfigurationSchema<Cost> cost() {
        ConfigurationSchema<Cost> base = Schemas.object(Cost::new)
                .required("sources", Schemas.set(source()), (c, v) -> c.sources = v)
                .optional("experience", experience(), Experience.ABSENT, (c, v) -> c.experience = v)
                .optional("items", Schemas.list(item()), Collections.<Item>emptyList(), (c, v) -> c.items = v)
                .optional("vault", vault(), Money.ABSENT, (c, v) -> c.vault = v)
                .build(Function.identity());
        return Schemas.validated(base, SettingsSchema::validateCost);
    }

    private static ConfigValidation validateCost(Cost cost) {
        Set<CostSourceType> sources = cost.sources;
        if (sources.isEmpty()) {
            return invalid("CONFIG_COST_SOURCES_EMPTY", "cost.sources");
        }
        if (sources.contains(CostSourceType.FREE) && sources.size() > 1) {
            return invalid("CONFIG_COST_FREE_EXCLUSIVE", "cost.sources");
        }
        if (sources.contains(CostSourceType.EXPERIENCE) && cost.experience == Experience.ABSENT) {
            return invalid("CONFIG_COST_SECTION_MISSING", "cost.experience");
        }
        if (sources.contains(CostSourceType.ITEMS) && cost.items.isEmpty()) {
            return invalid("CONFIG_COST_SECTION_MISSING", "cost.items");
        }
        if (sources.contains(CostSourceType.VAULT) && cost.vault == Money.ABSENT) {
            return invalid("CONFIG_COST_SECTION_MISSING", "cost.vault");
        }
        Set<Material> seen = EnumSet.noneOf(Material.class);
        for (Item item : cost.items) {
            if (!seen.add(item.material)) {
                return invalid("CONFIG_COST_ITEM_DUPLICATE", item.material.getKey().toString());
            }
        }
        return ConfigValidation.valid();
    }

    private static ConfigurationSchema<Experience> experience() {
        Map<String, Boolean> units = new LinkedHashMap<>();
        units.put("levels", Boolean.TRUE);
        units.put("points", Boolean.FALSE);
        return Schemas.object(Experience::new)
                .optional("unit", Schemas.enumeration(units), Boolean.TRUE, (e, v) -> e.levels = v)
                .required("base", Schemas.integer(0, MAX_COST), (e, v) -> e.base = v)
                .optional("per-effect", Schemas.integer(0, MAX_COST), 0, (e, v) -> e.perEffect = v)
                .build(Function.identity());
    }

    private static ConfigurationSchema<Item> item() {
        return Schemas.object(Item::new)
                .required("material", material(), (i, v) -> i.material = v)
                .required("base", Schemas.integer(0, MAX_COST), (i, v) -> i.base = v)
                .optional("per-effect", Schemas.integer(0, MAX_COST), 0, (i, v) -> i.perEffect = v)
                .build(Function.identity());
    }

    private static ConfigurationSchema<Money> vault() {
        return Schemas.object(Money::new)
                .required("base", Schemas.decimal(BigDecimal.ZERO, MAX_MONEY), (m, v) -> m.base = v)
                .optional("per-effect", Schemas.decimal(BigDecimal.ZERO, MAX_MONEY), BigDecimal.ZERO,
                        (m, v) -> m.perEffect = v)
                .build(Function.identity());
    }

    /** Схема-обёртка: значение из {@code base} проходит дополнительное преобразование с ошибкой. */
    static <B, T> ConfigurationSchema<T> derived(ConfigurationSchema<B> base,
                                                         Function<B, GCoreResult<T>> finish) {
        return Schemas.custom(new ConfigCodec<T>() {
            @Override
            public GCoreResult<T> decode(ConfigNode node) {
                GCoreResult<B> decoded = base.decode(node);
                return decoded.isSuccess() ? finish.apply(decoded.value().get())
                        : GCoreResult.<T>failure(decoded.problem().get());
            }

            @Override
            public ConfigNode encode(T value) {
                throw new UnsupportedOperationException("read-only schema");
            }
        }, value -> ConfigValidation.valid());
    }

    static GCoreProblem problem(String code, String field) {
        return GCoreProblem.of(code, ERROR_KEY).withContext(Collections.singletonMap("field", field));
    }

    private static ConfigValidation invalid(String code, String field) {
        return ConfigValidation.invalid(Collections.singletonList(problem(code, field)));
    }

    private static final class Root {
        private MergeProfile profile;
        private boolean allowRemix;
        private Set<PotionForm> forms;
        private MixLimits limits;
        private Set<EffectKey> blocked;
        private List<List<EffectKey>> incompatible;
        private Cost cost;

        private GCoreResult<AlchemistSettings> finish() {
            if (forms.isEmpty()) {
                return GCoreResult.failure(problem("CONFIG_FORMS_EMPTY", "forms"));
            }
            MixRules.Builder rules = MixRules.builder()
                    .profile(profile)
                    .allowRemix(allowRemix)
                    .forms(forms)
                    .limits(limits)
                    .blocked(blocked);
            for (List<EffectKey> pair : incompatible) {
                if (pair.size() != 2 || pair.get(0).equals(pair.get(1))) {
                    return GCoreResult.failure(problem("CONFIG_INCOMPATIBLE_PAIR", "incompatible"));
                }
                rules.incompatible(pair.get(0), pair.get(1));
            }
            return GCoreResult.success(new AlchemistSettings(rules.build(), cost.price(), cost.sources));
        }
    }

    private static final class LimitsBuilder {
        private int amplifier;
        private Duration duration;
        private int effects;
    }

    private static final class Cost {
        private Set<CostSourceType> sources;
        private Experience experience;
        private List<Item> items;
        private Money vault;

        private PriceFormula price() {
            if (sources.contains(CostSourceType.FREE)) {
                return PriceFormula.FREE;
            }
            CostFormula levels = null;
            CostFormula points = null;
            if (sources.contains(CostSourceType.EXPERIENCE)) {
                CostFormula formula = CostFormula.whole(experience.base, experience.perEffect);
                if (experience.levels) {
                    levels = formula;
                } else {
                    points = formula;
                }
            }
            Map<Material, CostFormula> materials = new EnumMap<>(Material.class);
            if (sources.contains(CostSourceType.ITEMS)) {
                for (Item item : items) {
                    materials.put(item.material, CostFormula.whole(item.base, item.perEffect));
                }
            }
            CostFormula money = sources.contains(CostSourceType.VAULT)
                    ? CostFormula.money(vault.base, vault.perEffect) : null;
            return PriceFormula.of(levels, points, materials, money);
        }
    }

    private static final class Experience {
        private static final Experience ABSENT = new Experience();
        private boolean levels;
        private int base;
        private int perEffect;
    }

    private static final class Item {
        private Material material;
        private int base;
        private int perEffect;
    }

    private static final class Money {
        private static final Money ABSENT = new Money();
        private BigDecimal base;
        private BigDecimal perEffect;
    }
}
