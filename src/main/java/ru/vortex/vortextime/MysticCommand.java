package ru.vortex.vortextime;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MysticCommand implements CommandExecutor, TabCompleter {

    private final VortexTimePlugin plugin;

    public MysticCommand(VortexTimePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        AirdropManager airdrops = plugin.getAirdrops();
        String sub = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "spawn":
                if (!sender.hasPermission("vortextime.admin")) {
                    Util.send(sender, "&cУ вас нет прав на эту команду.");
                    return true;
                }
                if (airdrops.isActive()) {
                    Util.send(sender, "&cМистический сундук уже активен. Используйте &e/mystic cancel");
                } else if (airdrops.spawn()) {
                    Util.send(sender, "&aМистический сундук создан!");
                } else {
                    Util.send(sender, "&cНе удалось найти безопасное место. Попробуйте ещё раз.");
                }
                return true;
            case "cancel":
                if (!sender.hasPermission("vortextime.admin")) {
                    Util.send(sender, "&cУ вас нет прав на эту команду.");
                    return true;
                }
                if (airdrops.cancel()) {
                    Util.send(sender, "&aМистический сундук убран.");
                } else {
                    Util.send(sender, "&7Активного сундука нет.");
                }
                return true;
            default:
                for (String line : airdrops.statusLines()) {
                    Util.send(sender, line);
                }
                return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = new ArrayList<>();
            subs.add("info");
            if (sender.hasPermission("vortextime.admin")) {
                subs.add("spawn");
                subs.add("cancel");
            }
            for (String s : subs) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    result.add(s);
                }
            }
        }
        return result;
    }
}
