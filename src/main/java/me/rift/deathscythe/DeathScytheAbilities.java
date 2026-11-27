package me.rift.deathscythe;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public class DeathScytheAbilities implements Listener {

    private static final String PREFIX = "§4§lDEATH SCYTHE §8» ";
    public static final String SOUL_REAPER = "Soul Reaper";
    public static final String DEATH_DOMAIN = "Death's Domain";

    private final DeathScythePlugin plugin;
    private final DeathScytheCooldowns cooldowns;
    private final DeathScytheDomain domain;

    public DeathScytheAbilities(DeathScythePlugin plugin, DeathScytheCooldowns cooldowns, DeathScytheDomain domain) {
        this.plugin = plugin;
        this.cooldowns = cooldowns;
        this.domain = domain;
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!DeathScytheItem.isDeathScythe(plugin, p.getInventory().getItemInMainHand())) return;

        e.setCancelled(true);
        if (p.isSneaking()) {
            useDeathDomain(p);
        } else {
            useSoulReaper(p);
        }
    }

    private boolean checkCooldown(Player p, String ability) {
        if (!cooldowns.isOnCooldown(p, ability)) return false;
        long secs = (cooldowns.getRemainingMs(p, ability) + 999) / 1000;
        p.sendMessage("§c" + ability + " is on cooldown! §7(" + DeathScytheCooldowns.clock(secs) + ")");
        return true;
    }

    // ---------------------------------------------------------------- Soul Reaper

    private void useSoulReaper(Player p) {
        if (checkCooldown(p, SOUL_REAPER)) return;

        FileConfiguration c = plugin.getConfig();
        double range = c.getDouble("abilities.soul-reaper.range", 25);
        double damage = c.getDouble("abilities.soul-reaper.damage", 6);
        double pullStrength = c.getDouble("abilities.soul-reaper.pull-strength", 1.6);
        int effectTicks = c.getInt("abilities.soul-reaper.effect-seconds", 3) * 20;
        long cooldown = c.getLong("abilities.soul-reaper.cooldown-seconds", 40);

        World world = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();

        RayTraceResult result = world.rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, 0.6,
                entity -> isValidTarget(p, entity));

        Location end = (result != null && result.getHitPosition() != null)
                ? result.getHitPosition().toLocation(world)
                : eye.clone().add(dir.clone().multiply(range));
        drawTrail(eye, end);
        world.playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.7f, 1.3f);

        Entity hit = result == null ? null : result.getHitEntity();
        if (!(hit instanceof LivingEntity target)) {
            // Missed: no cooldown used
            p.sendMessage("§cThe Soul Reaper hit nothing.");
            return;
        }

        cooldowns.start(p, SOUL_REAPER, cooldown);

        target.damage(damage, p);

        Vector pull = p.getLocation().toVector().subtract(target.getLocation().toVector());
        if (pull.lengthSquared() > 0.01) {
            pull.normalize().multiply(pullStrength).setY(0.4);
            target.setVelocity(pull);
        }

        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, effectTicks, 0));
        target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, effectTicks, 0));
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, effectTicks, 0));

        world.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
        p.sendMessage(PREFIX + "§cYou captured a soul!");
        if (target instanceof Player tp) {
            tp.sendMessage(PREFIX + "§cYou were hooked by the Soul Reaper!");
        }
    }

    private boolean isValidTarget(Player caster, Entity e) {
        if (!(e instanceof LivingEntity)) return false;
        if (e.equals(caster)) return false;
        if (e instanceof ArmorStand) return false;
        return !(e instanceof Player pl && pl.getGameMode() == GameMode.SPECTATOR);
    }

    private void drawTrail(Location from, Location to) {
        World w = from.getWorld();
        Vector step = to.toVector().subtract(from.toVector());
        double len = step.length();
        if (len < 0.1) return;
        step.normalize().multiply(0.5);
        Location cur = from.clone();
        for (double d = 0; d < len; d += 0.5) {
            w.spawnParticle(Particle.SOUL, cur, 1, 0, 0, 0, 0);
            cur.add(step);
        }
    }

    // ---------------------------------------------------------------- Death's Domain

    private void useDeathDomain(Player p) {
        if (checkCooldown(p, DEATH_DOMAIN)) return;

        if (domain.startDuel(p)) {
            cooldowns.start(p, DEATH_DOMAIN, plugin.getConfig().getLong("abilities.death-domain.cooldown-seconds", 1200));
        }
    }
}
