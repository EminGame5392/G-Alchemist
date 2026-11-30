// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import xyz.gortex.gmcplugins.alchemist.api.MixPrice;
import xyz.gortex.gmcplugins.alchemist.common.EffectKey;
import xyz.gortex.gmcplugins.alchemist.common.MergeProfile;
import xyz.gortex.gmcplugins.alchemist.common.MixLimits;
import xyz.gortex.gmcplugins.alchemist.common.PotionForm;
import xyz.gortex.gmcplugins.alchemist.paper.CoreFakes;
import xyz.gortex.gmcplugins.core.config.ConfigNode;
import xyz.gortex.gmcplugins.core.config.ConfigurationDefinition;
import xyz.gortex.gmcplugins.core.result.GCoreResult;

class SettingsSchemaTest {

    @Test
    void menuLayoutLoadsDefaultsAndRejectsCollisionsAndUnsafeMenuIds() {
        ConfigurationDefinition<MenuLayout> definition = MenuLayout.definition();
        MenuLayout bundled = definition.schema().decode(CoreFakes.resourceNode("galchemist/menu.yml")).value().get();
        assertEquals(2, bundled.first());
        assertEquals(4, bundled.second());
        assertEquals(6, bundled.mix());
        assertFalse(bundled.usesDeluxeMenus());
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("first-slot", 4);
        assertFalse(definition.schema().decode(CoreFakes.node(options)).isSuccess());
        options.clear();
        options.put("mode", "deluxemenus");
        options.put("deluxemenus-id", "mix; stop");
        assertFalse(definition.schema().decode(CoreFakes.node(options)).isSuccess());
        options.put("deluxemenus-id", "alchemy_1");
        assertTrue(definition.schema().decode(CoreFakes.node(options)).value().get().usesDeluxeMenus());
    }

    private static Map<String, Object> defaults() {
        return CoreFakes.resourceMap("galchemist/settings.yml");
    }

    private static GCoreResult<AlchemistSettings> decode(Map<String, Object> tree) {
        Map<String, Object> copy = new LinkedHashMap<>(tree);
        copy.remove("schema-version");
        return SettingsSchema.schema().decode(CoreFakes.node(copy));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cost(Map<String, Object> tree) {
        Map<String, Object> cost = new LinkedHashMap<>((Map<String, Object>) tree.get("cost"));
        tree.put("cost", cost);
        return cost;
    }

    private static void assertProblem(Map<String, Object> tree, String code, String field) {
        GCoreResult<AlchemistSettings> result = decode(tree);
        assertFalse(result.isSuccess(), "expected " + code);
        assertEquals(code, result.problem().get().code());
        if (field != null) {
            assertEquals(field, result.problem().get().context().get("field"));
        }
    }

    @Test
    void bundledDefaultsAreCautious() {
        assertEquals(1, defaults().get("schema-version"));
        ConfigNode node = CoreFakes.resourceNode("galchemist/settings.yml");
        AlchemistSettings settings = SettingsSchema.schema().decode(node).value().get();
        assertEquals(MergeProfile.MAX, settings.rules().profile());
        assertFalse(settings.rules().allowRemix());
        assertEquals(EnumSet.allOf(PotionForm.class), settings.rules().forms());
        assertEquals(MixLimits.CAUTIOUS.maxAmplifier(), settings.rules().limits().maxAmplifier());
        assertEquals(MixLimits.CAUTIOUS.maxDurationTicks(), settings.rules().limits().maxDurationTicks());
        assertEquals(MixLimits.CAUTIOUS.maxEffects(), settings.rules().limits().maxEffects());
        assertEquals(new java.util.HashSet<>(Arrays.asList(EffectKey.minecraft("instant_damage"),
                EffectKey.minecraft("poison"))), settings.rules().blocked());
        assertTrue(settings.rules().incompatible().isEmpty());
        assertEquals(EnumSet.of(CostSourceType.EXPERIENCE), settings.sources());
        assertFalse(settings.requiresEconomy());
        MixPrice price = settings.price().priceFor(2);
        assertEquals(3, price.getExperienceLevels());
        assertEquals(0, price.getExperiencePoints());
        assertTrue(price.getItems().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(price.getMoney()));
    }

    @Test
    void definitionUsesGCoreLayout() {
        ConfigurationDefinition<AlchemistSettings> definition = SettingsSchema.definition();
        assertEquals("galchemist", definition.pluginId());
        assertEquals("settings", definition.name());
        assertEquals(1, definition.version());
        assertThrows(UnsupportedOperationException.class,
                () -> SettingsSchema.schema().encode(decode(defaults()).value().get()));
    }

    @Test
    void minimalConfigUsesDefaults() {
        Map<String, Object> tree = new LinkedHashMap<>();
        Map<String, Object> cost = new LinkedHashMap<>();
        cost.put("sources", Collections.singletonList("free"));
        tree.put("cost", cost);
        AlchemistSettings settings = decode(tree).value().get();
        assertEquals(MergeProfile.MAX, settings.rules().profile());
        assertTrue(settings.rules().blocked().isEmpty());
        assertTrue(settings.price().priceFor(3).isFree());
    }

    @Test
    void allSourcesTogether() {
        Map<String, Object> tree = defaults();
        tree.put("merge-profile", "classic");
        tree.put("allow-remix", true);
        tree.put("forms", Arrays.asList("splash_potion"));
        tree.put("incompatible", Collections.singletonList(Arrays.asList("minecraft:speed", "minecraft:slowness")));
        Map<String, Object> limits = new LinkedHashMap<>();
        limits.put("max-amplifier", 3);
        limits.put("max-duration", "90s");
        limits.put("max-effects", 4);
        tree.put("limits", limits);
        Map<String, Object> cost = cost(tree);
        cost.put("sources", Arrays.asList("experience", "items", "vault"));
        Map<String, Object> experience = new LinkedHashMap<>();
        experience.put("unit", "points");
        experience.put("base", 10);
        experience.put("per-effect", 5);
        cost.put("experience", experience);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("material", "minecraft:glowstone_dust");
        item.put("base", 1);
        item.put("per-effect", 2);
        cost.put("items", Collections.singletonList(item));
        Map<String, Object> vault = new LinkedHashMap<>();
        vault.put("base", "100.5");
        vault.put("per-effect", "0.25");
        cost.put("vault", vault);
        AlchemistSettings settings = decode(tree).value().get();
        assertEquals(MergeProfile.CLASSIC, settings.rules().profile());
        assertTrue(settings.rules().allowRemix());
        assertEquals(EnumSet.of(PotionForm.SPLASH), settings.rules().forms());
        assertEquals(1, settings.rules().incompatible().size());
        assertEquals(3, settings.rules().limits().maxAmplifier());
        assertEquals(1800, settings.rules().limits().maxDurationTicks());
        assertEquals(4, settings.rules().limits().maxEffects());
        assertTrue(settings.requiresEconomy());
        MixPrice price = settings.price().priceFor(2);
        assertEquals(0, price.getExperienceLevels());
        assertEquals(20, price.getExperiencePoints());
        assertEquals(Integer.valueOf(5), price.getItems().get(Material.GLOWSTONE_DUST));
        assertEquals(0, new BigDecimal("101.00").compareTo(price.getMoney()));
    }

    @Test
    void rejectsInvalidValues() {
        Map<String, Object> tree = defaults();
        tree.put("merge-profile", "double");
        assertProblem(tree, "CONFIG_ENUM_INVALID", null);

        tree = defaults();
        tree.put("unknown", 1);
        assertProblem(tree, "CONFIG_UNKNOWN_KEY", "unknown");

        tree = defaults();
        tree.put("blocked-effects", Collections.singletonList("minecraft:flying"));
        assertProblem(tree, "CONFIG_EFFECT_UNKNOWN", "minecraft:flying");

        tree = defaults();
        tree.put("blocked-effects", Collections.singletonList("Not A Key"));
        assertProblem(tree, "CONFIG_EFFECT_UNKNOWN", "Not A Key");

        tree = defaults();
        tree.put("forms", Collections.emptyList());
        assertProblem(tree, "CONFIG_FORMS_EMPTY", "forms");

        tree = defaults();
        tree.put("incompatible", Collections.singletonList(Collections.singletonList("minecraft:speed")));
        assertProblem(tree, "CONFIG_INCOMPATIBLE_PAIR", "incompatible");

        tree = defaults();
        tree.put("incompatible", Collections.singletonList(Arrays.asList("minecraft:speed", "minecraft:speed")));
        assertProblem(tree, "CONFIG_INCOMPATIBLE_PAIR", "incompatible");

        tree = defaults();
        Map<String, Object> limits = new LinkedHashMap<>();
        limits.put("max-duration", "0s");
        tree.put("limits", limits);
        assertProblem(tree, "CONFIG_DURATION_OUT_OF_RANGE", "limits.max-duration");

        tree = defaults();
        tree.remove("cost");
        assertProblem(tree, "CONFIG_FIELD_MISSING", "cost");
    }

    @Test
    void rejectsInvalidCost() {
        Map<String, Object> tree = defaults();
        cost(tree).put("sources", Collections.emptyList());
        assertProblem(tree, "CONFIG_COST_SOURCES_EMPTY", "cost.sources");

        tree = defaults();
        cost(tree).put("sources", Arrays.asList("free", "experience"));
        assertProblem(tree, "CONFIG_COST_FREE_EXCLUSIVE", "cost.sources");

        tree = defaults();
        cost(tree).remove("experience");
        assertProblem(tree, "CONFIG_COST_SECTION_MISSING", "cost.experience");

        tree = defaults();
        cost(tree).put("sources", Collections.singletonList("items"));
        assertProblem(tree, "CONFIG_COST_SECTION_MISSING", "cost.items");

        tree = defaults();
        cost(tree).put("sources", Collections.singletonList("vault"));
        assertProblem(tree, "CONFIG_COST_SECTION_MISSING", "cost.vault");

        tree = defaults();
        cost(tree).put("sources", Collections.singletonList("barter"));
        assertProblem(tree, "CONFIG_ENUM_INVALID", null);

        for (String material : new String[] {"minecraft:no_such_item", "minecraft:air", "glowstone_dust",
                "minecraft:water"}) {
            tree = defaults();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("material", material);
            item.put("base", 1);
            cost(tree).put("items", Collections.singletonList(item));
            assertProblem(tree, "CONFIG_MATERIAL_UNKNOWN", material);
        }

        tree = defaults();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("material", "minecraft:glowstone_dust");
        item.put("base", 1);
        cost(tree).put("sources", Collections.singletonList("items"));
        cost(tree).put("items", Arrays.asList(item, item));
        assertProblem(tree, "CONFIG_COST_ITEM_DUPLICATE", "minecraft:glowstone_dust");

        tree = defaults();
        Map<String, Object> experience = new LinkedHashMap<>();
        experience.put("base", SettingsSchema.MAX_COST + 1);
        cost(tree).put("experience", experience);
        assertProblem(tree, "CONFIG_INTEGER_OUT_OF_RANGE", null);
    }

    @Test
    void settingsRequireSources() {
        AlchemistSettings settings = decode(defaults()).value().get();
        assertThrows(IllegalArgumentException.class, () -> new AlchemistSettings(settings.rules(),
                settings.price(), EnumSet.noneOf(CostSourceType.class)));
        assertEquals("vault", CostSourceType.VAULT.configKey());
    }
}
