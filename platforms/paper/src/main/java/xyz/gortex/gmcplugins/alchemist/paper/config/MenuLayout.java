// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only
// gortex | https://g-world.fun

package xyz.gortex.gmcplugins.alchemist.paper.config;

import java.util.function.Function;
import org.bukkit.Material;
import xyz.gortex.gmcplugins.core.config.ConfigurationDefinition;
import xyz.gortex.gmcplugins.core.config.ConfigurationSchema;
import xyz.gortex.gmcplugins.core.config.Schemas;
import xyz.gortex.gmcplugins.core.result.GCoreResult;

public final class MenuLayout {
    private String mode;
    private String deluxeMenu;
    private String title;
    private String button;
    private int first;
    private int second;
    private int mix;
    private Material buttonMaterial;
    private Material fill;

    public static ConfigurationDefinition<MenuLayout> definition() {
        ConfigurationSchema<MenuLayout> base = Schemas.object(MenuLayout::new)
                .optional("mode", Schemas.string(), "native", (m, v) -> m.mode = v)
                .optional("deluxemenus-id", Schemas.string(), "alchemist", (m, v) -> m.deluxeMenu = v)
                .optional("title", Schemas.string(), "Алхимик", (m, v) -> m.title = v)
                .optional("mix-text", Schemas.string(), "Смешать", (m, v) -> m.button = v)
                .optional("first-slot", Schemas.integer(0, 8), 2, (m, v) -> m.first = v)
                .optional("second-slot", Schemas.integer(0, 8), 4, (m, v) -> m.second = v)
                .optional("mix-slot", Schemas.integer(0, 8), 6, (m, v) -> m.mix = v)
                .optional("mix-material", SettingsSchema.material(), Material.BREWING_STAND,
                        (m, v) -> m.buttonMaterial = v)
                .optional("fill-material", SettingsSchema.material(), Material.BLACK_STAINED_GLASS_PANE,
                        (m, v) -> m.fill = v)
                .build(Function.identity());
        return ConfigurationDefinition.of("galchemist", "menu", 1, SettingsSchema.derived(base, MenuLayout::check));
    }

    private static GCoreResult<MenuLayout> check(MenuLayout menu) {
        if (!"native".equals(menu.mode) && !"deluxemenus".equals(menu.mode)) {
            return invalid("mode");
        }
        if (!menu.deluxeMenu.matches("[a-zA-Z0-9_-]{1,64}")) {
            return invalid("deluxemenus-id");
        }
        if (menu.first == menu.second || menu.first == menu.mix || menu.second == menu.mix) {
            return invalid("first-slot/second-slot/mix-slot");
        }
        if (menu.title.trim().isEmpty() || menu.title.length() > 64) {
            return invalid("title");
        }
        if (menu.button.trim().isEmpty() || menu.button.length() > 100) {
            return invalid("mix-text");
        }
        return GCoreResult.success(menu);
    }

    private static GCoreResult<MenuLayout> invalid(String field) {
        return GCoreResult.failure(SettingsSchema.problem("CONFIG_MENU_INVALID", field));
    }

    public boolean usesDeluxeMenus() { return "deluxemenus".equals(mode); }
    public String deluxeMenu() { return deluxeMenu; }
    public String title() { return title; }
    public String button() { return button; }
    public int first() { return first; }
    public int second() { return second; }
    public int mix() { return mix; }
    public Material buttonMaterial() { return buttonMaterial; }
    public Material fill() { return fill; }
    public boolean input(int slot) { return slot == first || slot == second; }
}
