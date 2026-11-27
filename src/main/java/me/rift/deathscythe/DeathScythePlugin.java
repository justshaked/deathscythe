package me.rift.deathscythe;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public class DeathScythePlugin extends JavaPlugin {

    private static DeathScythePlugin instance;
    private DeathScytheCooldowns cooldowns;
    private DeathScytheDomain domain;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        cooldowns = new DeathScytheCooldowns(this);
        domain = new DeathScytheDomain(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new DeathScythePassive(this), this);
        pm.registerEvents(new DeathScytheAbilities(this, cooldowns, domain), this);
        pm.registerEvents(domain, this);
        pm.registerEvents(cooldowns, this);

        PluginCommand cmd = getCommand("riftsmp");
        if (cmd != null) {
            DeathScytheCommand handler = new DeathScytheCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        getLogger().info("Death Scythe enabled!");
    }

    @Override
    public void onDisable() {
        if (domain != null) domain.shutdown();
        if (cooldowns != null) cooldowns.clearAll();
    }

    public static DeathScythePlugin getInstance() {
        return instance;
    }
}
