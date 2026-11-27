package me.rift.deathscythe;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class DeathScytheCommand implements CommandExecutor, TabCompleter {

    private final DeathScythePlugin plugin;

    public DeathScytheCommand(DeathScythePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("give") && args[1].equalsIgnoreCase("deathscythe")) {
            if (!sender.isOp() && !sender.hasPermission("deathscythe.give")) {
                sender.sendMessage("§cYou don't have permission!");
                return true;
            }

            Player target;
            if (args.length >= 3) {
                target = Bukkit.getPlayerExact(args[2]);
            } else if (sender instanceof Player self) {
                target = self;
            } else {
                sender.sendMessage("§cUsage: /riftsmp give deathscythe <player>");
                return true;
            }

            if (target == null) {
                sender.sendMessage("§cPlayer not found!");
                return true;
            }

            target.getInventory().addItem(DeathScytheItem.create(plugin));
            target.sendMessage("§4§lYou received the Death Scythe!");
            sender.sendMessage("§aGiven Death Scythe to " + target.getName());
            return true;
        }

        sender.sendMessage("§cUsage: /riftsmp give deathscythe <player>");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("give");
        } else if (args.length == 2) {
            out.add("deathscythe");
        } else if (args.length == 3) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
        out.removeIf(s -> !s.toLowerCase().startsWith(last));
        return out;
    }
}
