package me.rift.deathscythe;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class DeathScytheDomain implements Listener {

    private static final String PREFIX = "§4§lDEATH'S DOMAIN §8» ";

    /** Empty void world. */
    private static class VoidGenerator extends ChunkGenerator {
        @Override
        public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, 0.5, 101, 0.5);
        }
    }

    private static class Duel {
        final int slot;
        final Player caster;
        final Player opponent;
        final Map<UUID, Location> origin = new HashMap<>();
        BossBar bar;
        BukkitTask task;
        int remaining;
        boolean ended;

        Duel(int slot, Player caster, Player opponent) {
            this.slot = slot;
            this.caster = caster;
            this.opponent = opponent;
        }

        Player other(Player p) {
            return p.equals(caster) ? opponent : caster;
        }
    }

    private final DeathScythePlugin plugin;
    private final Map<UUID, Duel> duels = new HashMap<>();
    private final Set<Integer> usedSlots = new HashSet<>();
    private World world;

    public DeathScytheDomain(DeathScythePlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- world + arena

    private World getDomainWorld() {
        if (world != null) return world;
        String name = plugin.getConfig().getString("domain.world-name", "deathscythe_void");
        World w = Bukkit.getWorld(name);
        if (w == null) {
            w = new WorldCreator(name)
                    .environment(World.Environment.NORMAL)
                    .generator(new VoidGenerator())
                    .createWorld();
        }
        if (w != null) {
            w.setStorm(false);
            w.setThundering(false);
            w.setTime(6000);
        }
        world = w;
        return w;
    }

    /** Builds an arena for the slot and returns the centre (standing position). */
    private Location buildArena(int slot) {
        FileConfiguration c = plugin.getConfig();
        World w = getDomainWorld();
        int r = c.getInt("domain.platform-radius", 15);
        int y = c.getInt("domain.platform-y", 100);
        int h = c.getInt("domain.barrier-height", 8);
        Material floor = Material.matchMaterial(c.getString("domain.platform-material", "OBSIDIAN"));
        if (floor == null) floor = Material.OBSIDIAN;

        int cx = slot * 200;
        int cz = 0;

        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                int d2 = x * x + z * z;
                if (d2 <= r * r) {
                    w.getBlockAt(cx + x, y, cz + z).setType(floor);
                    w.getBlockAt(cx + x, y + h + 1, cz + z).setType(Material.BARRIER); // roof
                } else if (d2 <= (r + 1) * (r + 1)) {
                    for (int dy = 0; dy <= h + 1; dy++) {
                        w.getBlockAt(cx + x, y + dy, cz + z).setType(Material.BARRIER);
                    }
                }
            }
        }
        return new Location(w, cx + 0.5, y + 1, cz + 0.5);
    }

    private int allocateSlot() {
        int s = 0;
        while (usedSlots.contains(s)) s++;
        usedSlots.add(s);
        return s;
    }

    // ---------------------------------------------------------------- duel lifecycle

    /** Returns true if the duel actually started (cooldown should then begin). */
    public boolean startDuel(Player caster) {
        FileConfiguration c = plugin.getConfig();

        if (duels.containsKey(caster.getUniqueId())) {
            caster.sendMessage("§cYou are already in a domain!");
            return false;
        }

        World w = getDomainWorld();
        if (w == null || caster.getWorld().equals(w)) {
            caster.sendMessage("§cDeath's Domain is currently unavailable.");
            return false;
        }

        double range = c.getDouble("abilities.death-domain.opponent-range", 8);
        Player opponent = null;
        double best = range * range;
        for (Player o : caster.getWorld().getPlayers()) {
            if (o.equals(caster) || o.isDead()) continue;
            if (o.getGameMode() == GameMode.SPECTATOR) continue;
            if (duels.containsKey(o.getUniqueId())) continue;
            double d = o.getLocation().distanceSquared(caster.getLocation());
            if (d <= best) {
                best = d;
                opponent = o;
            }
        }
        if (opponent == null) {
            caster.sendMessage("§cYou need an opponent within " + (int) range + " blocks!");
            return false;
        }

        int slot = allocateSlot();
        Location center = buildArena(slot);
        Duel duel = new Duel(slot, caster, opponent);
        duel.origin.put(caster.getUniqueId(), caster.getLocation().clone());
        duel.origin.put(opponent.getUniqueId(), opponent.getLocation().clone());
        duels.put(caster.getUniqueId(), duel);
        duels.put(opponent.getUniqueId(), duel);

        Location casterSpot = center.clone().add(5, 0, 0);
        casterSpot.setYaw(90f);   // facing -X
        Location oppSpot = center.clone().add(-5, 0, 0);
        oppSpot.setYaw(-90f);     // facing +X

        caster.teleport(casterSpot);
        opponent.teleport(oppSpot);

        int seconds = c.getInt("abilities.death-domain.duration-seconds", 300);
        int amp = Math.max(0, c.getInt("abilities.death-domain.slowness-level", 1) - 1);
        opponent.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, seconds * 20, amp));

        caster.sendMessage(PREFIX + "§cYour duel has begun!");
        opponent.sendMessage(PREFIX + "§cYou were dragged into Death's Domain!");

        duel.remaining = seconds;
        duel.bar = Bukkit.createBossBar(timerTitle(seconds), BarColor.RED, BarStyle.SOLID);
        duel.bar.addPlayer(caster);
        duel.bar.addPlayer(opponent);

        final int total = seconds;
        duel.task = new BukkitRunnable() {
            @Override
            public void run() {
                duel.remaining--;
                if (duel.remaining <= 0) {
                    end(duel, null, null);
                    return;
                }
                duel.bar.setTitle(timerTitle(duel.remaining));
                duel.bar.setProgress(Math.max(0.0, Math.min(1.0, duel.remaining / (double) total)));
            }
        }.runTaskTimer(plugin, 20L, 20L);

        return true;
    }

    private String timerTitle(int secs) {
        return String.format("§4Death's Domain §8- §c%02d:%02d", secs / 60, secs % 60);
    }

    /** Ends a duel and sends everybody (except the dead/quitting loser) back. */
    private void end(Duel d, Player winner, Player loser) {
        if (d.ended) return;
        d.ended = true;

        if (d.task != null) d.task.cancel();
        if (d.bar != null) d.bar.removeAll();
        duels.remove(d.caster.getUniqueId());
        duels.remove(d.opponent.getUniqueId());
        usedSlots.remove(d.slot);

        d.opponent.removePotionEffect(PotionEffectType.SLOWNESS);

        for (Player p : new Player[]{d.caster, d.opponent}) {
            if (p.equals(loser) || !p.isOnline()) continue;
            Location back = d.origin.get(p.getUniqueId());
            if (back != null) p.teleport(back);
            if (winner != null && p.equals(winner)) {
                p.sendMessage(PREFIX + "§aYou won the duel!");
            } else if (winner == null) {
                p.sendMessage(PREFIX + "§cThe duel has ended!");
            }
        }
    }

    public void shutdown() {
        for (Duel d : new HashSet<>(duels.values())) {
            end(d, null, null);
        }
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Duel d = duels.get(victim.getUniqueId());
        if (d == null) return;

        // Items/XP would be lost in the void world, so drop them where the duel started.
        Location origin = d.origin.get(victim.getUniqueId());
        if (origin != null && origin.getWorld() != null) {
            if (!e.getKeepInventory()) {
                for (ItemStack it : e.getDrops()) {
                    if (it != null && it.getType() != Material.AIR) {
                        origin.getWorld().dropItemNaturally(origin, it);
                    }
                }
                e.getDrops().clear();
            }
            if (!e.getKeepLevel() && e.getDroppedExp() > 0) {
                int xp = e.getDroppedExp();
                origin.getWorld().spawn(origin, ExperienceOrb.class, orb -> orb.setExperience(xp));
                e.setDroppedExp(0);
            }
        }

        end(d, d.other(victim), victim);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player q = e.getPlayer();
        Duel d = duels.get(q.getUniqueId());
        if (d == null) return;

        Location back = d.origin.get(q.getUniqueId());
        if (back != null) q.teleport(back);
        end(d, d.other(q), q);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        if (!duels.containsKey(e.getPlayer().getUniqueId())) return;
        PlayerTeleportEvent.TeleportCause cause = e.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                || cause == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cYou can't escape Death's Domain!");
        }
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (world != null && e.getLocation().getWorld() != null && e.getLocation().getWorld().equals(world)) {
            e.setCancelled(true);
        }
    }
}
