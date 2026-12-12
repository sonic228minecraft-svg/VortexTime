package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class TalismanCommand implements CommandExecutor, TabCompleter {

    private final VortexTimePlugin plugin;

    public TalismanCommand(VortexTimePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("vortextime.admin")) {
            Util.send(sender, "&cУ вас нет прав на эту команду.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            Util.send(sender, "&dДоступные талисманы:");
            for (TalismanType t : TalismanType.values()) {
                Util.send(sender, "&8▪ &e" + t.getKey() + " &7— " + t.getDisplayName());
            }
            Util.send(sender, "&7Использование: &e/talisman give <игрок> <berserk|titan|phantom>");
            return true;
        }
        if (!args[0].equalsIgnoreCase("give") || args.length < 3) {
            Util.send(sender, "&cИспользование: &e/talisman give <игрок> <berserk|titan|phantom>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Util.send(sender, "&cИгрок &f" + args[1] + " &cне найден онлайн.");
            return true;
        }
        TalismanType type = TalismanType.fromKey(args[2]);
        if (type == null) {
            Util.send(sender, "&cТип должен быть: &fberserk, titan, phantom");
            return true;
        }
        ItemStack item = plugin.getTalismans().create(type);
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
        Util.send(sender, "&aВыдано: " + type.getDisplayName() + " &aигроку &f" + target.getName());
        if (!sender.equals(target)) {
            Util.send(target, "&aВы получили " + type.getDisplayName() + "&a. Держите в &eлевой руке&a!");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (!sender.hasPermission("vortextime.admin")) {
            return result;
        }
        if (args.length == 1) {
            addMatching(result, "give", args[0]);
            addMatching(result, "list", args[0]);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                addMatching(result, p.getName(), args[1]);
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (TalismanType t : TalismanType.values()) {
                addMatching(result, t.getKey(), args[2]);
            }
        }
        return result;
    }

    private void addMatching(List<String> out, String option, String prefix) {
        if (option.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
            out.add(option);
        }
    }
}
