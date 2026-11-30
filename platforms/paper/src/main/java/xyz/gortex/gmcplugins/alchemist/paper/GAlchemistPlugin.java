// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.paper;

import java.io.IOException;
import java.util.Iterator;
import java.util.ServiceLoader;
import java.util.logging.Level;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.gortex.gmcplugins.alchemist.paper.config.DefaultFiles;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProvider;
import xyz.gortex.gmcplugins.alchemist.paper.cost.MoneyProviderFactory;
import xyz.gortex.gmcplugins.alchemist.paper.potion.BukkitPotionItems;
import xyz.gortex.gmcplugins.core.GCoreApi;

/** Точка входа G-Alchemist для Paper/Purpur 1.16.5 поверх G-Core legacy. */
public final class GAlchemistPlugin extends JavaPlugin {
    private AlchemistRuntime runtime;

    @Override
    @SuppressWarnings("deprecation")
    public void onEnable() {
        RegisteredServiceProvider<GCoreApi> core = getServer().getServicesManager().getRegistration(GCoreApi.class);
        if (core == null) {
            getLogger().severe("G-Core API is not available; G-Alchemist is disabled");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            DefaultFiles files = new DefaultFiles(getDataFolder().toPath().getParent().resolve("G-Core"),
                    this::getResource);
            if (files.install()) {
                getLogger().info("G-Alchemist: default files written to " + files.settingsFile().getParent()
                        + " and " + files.localeFile().getParent());
            }
            // Формат маркера утверждён как galchemist:mix (спецификация, PDC-маркер),
            // а NamespacedKey(plugin, ...) дал бы пространство g-alchemist.
            BukkitPotionItems items = new BukkitPotionItems(new NamespacedKey("galchemist", "mix"));
            runtime = new AlchemistRuntime(getServer(), getLogger(), core.getProvider(), items, money(),
                    getServer().getPluginManager()::callEvent);
            runtime.installMenu(this, core.getProvider());
            runtime.loadInitial();
        } catch (IOException | RuntimeException failure) {
            getLogger().log(Level.SEVERE, "G-Alchemist failed to start", failure);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        AlchemistRuntime current = runtime;
        runtime = null;
        if (current != null) {
            current.close();
        }
    }

    private MoneyProvider money() {
        Iterator<MoneyProviderFactory> factories =
                ServiceLoader.load(MoneyProviderFactory.class, getClassLoader()).iterator();
        return factories.hasNext() ? factories.next().create(getServer(), getLogger()) : null;
    }
}
