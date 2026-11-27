package me.rift.deathscythe;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DeathScytheCooldowns implements Listener {

    private final DeathScythePlugin plugin;
    private final Map<UUID, Map<String, Long>> expiry = new HashMap<>();
    private final Map<UUID, Map<String, BossBar>> bars = new HashMap<>();

    public DeathScytheCooldowns(DeathScythePlugin plugin) {
        this.plugin = plugin;
    }

    public long getRemainingMs(Player p, String ability) {
        Map<String, Long> m = expiry.get(p.getUniqueId());
        if (m == null) return 0;
        return Math.max(0, m.getOrDefault(ability, 0L) - System.currentTimeMillis());
    }

    public boolean isOnCooldown(Player p, String ability) {
        return getRemainingMs(p, ability) > 0;
    }

    public static String clock(long seconds) {
        if (seconds >= 60) return String.format("%d:%02d", seconds / 60, seconds % 60);
        return seconds + "s";
    }

    public void start(Player p, String ability, long seconds) {
        UUID uuid = p.getUniqueId();
        long end = System.currentTimeMillis() + seconds * 1000L;
        expiry.computeIfAbsent(uuid, k -> new HashMap<>()).put(ability, end);

        Map<String, BossBar> mine = bars.computeIfAbsent(uuid, k -> new HashMap<>());
        BossBar old = mine.remove(ability);
        if (old != null) old.removeAll();

        BossBar bar = Bukkit.createBossBar("§4" + ability + " §8- §cCooldown: §f" + clock(seconds),
                BarColor.RED, BarStyle.SOLID);
        bar.addPlayer(p);
        mine.put(ability, bar);

        new BukkitRunnable() {
            @Override
            public void run() {
                Map<String, BossBar> m = bars.get(uuid);
                boolean current = m != null && m.get(ability) == bar;
                long rem = end - System.currentTimeMillis();
                if (!p.isOnline() || rem <= 0 || !current) {
                    bar.removeAll();
                    if (current) m.remove(ability);
                    cancel();
                    return;
                }
                bar.setTitle("§4" + ability + " §8- §cCooldown: §f" + clock((rem + 999) / 1000));
                bar.setProgress(Math.min(1.0, Math.max(0.0, rem / (seconds * 1000.0))));
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Map<String, BossBar> m = bars.remove(e.getPlayer().getUniqueId());
        if (m != null) m.values().forEach(BossBar::removeAll);
    }

    public void clearAll() {
        bars.values().forEach(m -> m.values().forEach(BossBar::removeAll));
        bars.clear();
    }
}
