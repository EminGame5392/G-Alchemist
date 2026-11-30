// Copyright (c) 2026 gortex — https://gortex.xyz — https://gortex.xyz/gmcplugins
// SPDX-License-Identifier: GPL-3.0-only

package xyz.gortex.gmcplugins.alchemist.testeconomy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixFailEvent;
import xyz.gortex.gmcplugins.alchemist.api.event.AlchemistMixSuccessEvent;
import xyz.gortex.gmcplugins.alchemist.common.EffectInstance;
import xyz.gortex.gmcplugins.alchemist.common.VanillaPotionTable;
import xyz.gortex.gmcplugins.alchemist.paper.potion.EffectNames;

/** Стендовый плагин: экономика, журнал событий смешивания и сверка таблицы зелий. */
public final class TestEconomyPlugin extends JavaPlugin implements Listener {
    private TestEconomy economy;

    @Override
    public void onLoad() {
        // Регистрация до включения G-Alchemist: он ищет экономику при каждом обращении,
        // но предупреждение при старте зависит от неё.
        economy = new TestEconomy(getLogger());
        getServer().getServicesManager().register(Economy.class, economy, this, ServicePriority.Highest);
    }

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("[TestEco] economy registered: " + economy.getName());
    }

    @EventHandler
    public void onSuccess(AlchemistMixSuccessEvent event) {
        getLogger().info("[TestEco] mix success " + event.getPlayer().getName() + " charged=" + event.getCharged()
                + " result=" + describe(event.getResult()));
    }

    @EventHandler
    public void onFail(AlchemistMixFailEvent event) {
        getLogger().info("[TestEco] mix fail " + event.getPlayer().getName() + " reason=" + event.getReason());
    }

    private static String describe(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof PotionMeta)) {
            return String.valueOf(item);
        }
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        List<String> effects = new ArrayList<>();
        for (PotionEffect effect : meta.getCustomEffects()) {
            effects.add(effect.getType().getName() + "/" + effect.getAmplifier() + "/" + effect.getDuration());
        }
        return item.getType() + " base=" + meta.getBasePotionData().getType() + " effects=" + effects;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return false;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "set":
                if (args.length != 3) {
                    return false;
                }
                economy.set(args[1], Double.parseDouble(args[2]));
                report(sender, "balance " + args[1] + " = " + economy.balance(args[1]));
                return true;
            case "get":
                if (args.length != 2) {
                    return false;
                }
                report(sender, "balance " + args[1] + " = " + economy.balance(args[1]));
                return true;
            case "fault":
                return fault(sender, args);
            case "potions":
                checkPotions(sender);
                return true;
            default:
                return false;
        }
    }

    private boolean fault(CommandSender sender, String[] args) {
        if (args.length == 2 && "reset".equalsIgnoreCase(args[1])) {
            economy.failWithdraw = false;
            economy.failDeposit = false;
            economy.drainExperience = false;
        } else if (args.length == 3) {
            boolean on = "on".equalsIgnoreCase(args[2]);
            switch (args[1].toLowerCase(Locale.ROOT)) {
                case "withdraw":
                    economy.failWithdraw = on;
                    break;
                case "deposit":
                    economy.failDeposit = on;
                    break;
                case "drain-xp":
                    economy.drainExperience = on;
                    break;
                default:
                    return false;
            }
        } else {
            return false;
        }
        report(sender, "faults withdraw=" + economy.failWithdraw + " deposit=" + economy.failDeposit
                + " drain-xp=" + economy.drainExperience);
        return true;
    }

    /** Сравнивает эффекты каждого варианта зелья у сервера с {@link VanillaPotionTable}. */
    @SuppressWarnings("deprecation")
    private void checkPotions(CommandSender sender) {
        int checked = 0;
        int mismatches = 0;
        for (PotionType type : PotionType.values()) {
            boolean[][] variants = {{false, false}, {true, false}, {false, true}};
            for (boolean[] variant : variants) {
                boolean extended = variant[0];
                boolean upgraded = variant[1];
                if ((extended && !type.isExtendable()) || (upgraded && !type.isUpgradeable())) {
                    continue;
                }
                checked++;
                List<String> server = new ArrayList<>();
                Collection<PotionEffect> effects = org.bukkit.potion.Potion.getBrewer()
                        .getEffects(type, upgraded, extended);
                for (PotionEffect effect : effects) {
                    server.add(effect.getType().getName() + "/" + effect.getAmplifier() + "/" + effect.getDuration());
                }
                List<String> table = new ArrayList<>();
                Optional<List<EffectInstance>> expected = VanillaPotionTable.effects(type.name(), extended, upgraded);
                if (expected.isPresent()) {
                    for (EffectInstance effect : expected.get()) {
                        table.add(EffectNames.bukkitName(effect.key()).orElse(effect.key().value()) + "/"
                                + effect.amplifier() + "/" + effect.durationTicks());
                    }
                } else {
                    table.add("<absent>");
                }
                Collections.sort(server);
                Collections.sort(table);
                if (!server.equals(table)) {
                    mismatches++;
                    getLogger().warning("[TestEco] potion mismatch " + type + " extended=" + extended
                            + " upgraded=" + upgraded + " server=" + server + " table=" + table);
                }
            }
        }
        report(sender, "potions checked=" + checked + " mismatches=" + mismatches);
    }

    private void report(CommandSender sender, String message) {
        getLogger().info("[TestEco] " + message);
        if (sender instanceof org.bukkit.entity.Player) {
            sender.sendMessage("[TestEco] " + message);
        }
    }
}
