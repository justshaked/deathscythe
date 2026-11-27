package me.rift.deathscythe;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class DeathScytheItem {

    private DeathScytheItem() {}

    private static NamespacedKey key(DeathScythePlugin plugin) {
        return new NamespacedKey(plugin, "death_scythe");
    }

    /** "40 seconds", "20 minutes", "5 minutes" ... */
    public static String formatTime(long seconds) {
        if (seconds >= 60 && seconds % 60 == 0) {
            long m = seconds / 60;
            return m + (m == 1 ? " minute" : " minutes");
        }
        return seconds + (seconds == 1 ? " second" : " seconds");
    }

    private static String num(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    public static ItemStack create(DeathScythePlugin plugin) {
        FileConfiguration c = plugin.getConfig();

        int hits = c.getInt("passive.hits-required", 15);
        int blindSec = c.getInt("passive.blindness-seconds", 3);

        long reaperCd = c.getLong("abilities.soul-reaper.cooldown-seconds", 40);
        double reaperDmg = c.getDouble("abilities.soul-reaper.damage", 6);
        int reaperFx = c.getInt("abilities.soul-reaper.effect-seconds", 3);

        long domainCd = c.getLong("abilities.death-domain.cooldown-seconds", 1200);
        long domainDur = c.getLong("abilities.death-domain.duration-seconds", 300);

        List<String> lore = new ArrayList<>();
        lore.add("§7Spreads chaos across the world.");
        lore.add("§7Forged in the depths of the Nether,");
        lore.add("§7a weapon so powerful only the strongest can wield it.");
        lore.add("");
        lore.add("§4Passive §8- §cDeath's Mark");
        lore.add("§7Every §f" + hits + "th §7hit blinds your enemy");
        lore.add("§7for §f" + blindSec + " seconds§7.");
        lore.add("");
        lore.add("§4Soul Reaper §8(§7Offhand key§8) §8- §c" + formatTime(reaperCd) + " cooldown");
        lore.add("§7Throw the scythe and hook an enemy toward you,");
        lore.add("§7dealing §f" + num(reaperDmg) + " damage §7and inflicting Blindness,");
        lore.add("§7Weakness and Slowness for §f" + reaperFx + " seconds§7.");
        lore.add("");
        lore.add("§4Death's Domain §8(§7Shift + Offhand key§8) §8- §c" + formatTime(domainCd) + " cooldown");
        lore.add("§7Drag yourself and a nearby enemy into your own");
        lore.add("§7domain for a §f" + formatTime(domainDur) + " §7duel to the death.");
        lore.add("§7Your opponent is slowed for the whole fight.");

        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(c.getString("weapon.name", "§4§lDeath Scythe"));
        meta.setLore(lore);
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(key(plugin), PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isDeathScythe(DeathScythePlugin plugin, ItemStack item) {
        if (item == null || item.getType() != Material.NETHERITE_SWORD || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta.getPersistentDataContainer().has(key(plugin), PersistentDataType.BYTE)) return true;
        // Old scythes (from v1.0) only had the display name
        return meta.hasDisplayName()
                && meta.getDisplayName().equals(plugin.getConfig().getString("weapon.name", "§4§lDeath Scythe"));
    }
}
