package me.rift.deathscythe;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DeathScythePassive implements Listener {

    private final DeathScythePlugin plugin;
    private final Map<UUID, Integer> hitCounts = new HashMap<>();

    public DeathScythePassive(DeathScythePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        if (!DeathScytheItem.isDeathScythe(plugin, p.getInventory().getItemInMainHand())) return;

        int required = plugin.getConfig().getInt("passive.hits-required", 15);
        int count = hitCounts.merge(p.getUniqueId(), 1, Integer::sum);

        if (count >= required) {
            hitCounts.put(p.getUniqueId(), 0);
            int ticks = plugin.getConfig().getInt("passive.blindness-seconds", 3) * 20;
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 0));
            p.sendMessage("§4§lDEATH SCYTHE §8» §cYour " + required + "th hit has blinded your enemy!");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        hitCounts.remove(e.getPlayer().getUniqueId());
    }
}
