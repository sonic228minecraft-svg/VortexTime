package ru.vortex.vortextime;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class BuyerCommand implements CommandExecutor, TabCompleter {

    private final VortexTimePlugin plugin;

    public BuyerCommand(VortexTimePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            Util.send(sender, "&cЭта команда доступна только игрокам.");
            return true;
        }
        Player player = (Player) sender;
        if (args.length > 0 && args[0].equalsIgnoreCase("balance")) {
            Util.send(player, "&7Ваш баланс: &a" + plugin.getEconomy().format(plugin.getEconomy().getBalance(player)));
            return true;
        }
        plugin.getBuyer().open(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1 && "balance".startsWith(args[0].toLowerCase())) {
            result.add("balance");
        }
        return result;
    }
}
