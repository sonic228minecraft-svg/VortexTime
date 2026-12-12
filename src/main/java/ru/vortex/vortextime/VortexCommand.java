package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public final class VortexCommand implements CommandExecutor, TabCompleter {

    private final VortexTimePlugin plugin;

    public VortexCommand(VortexTimePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "giveblock":
                giveBlock(sender, args);
                break;
            case "trust":
                trust(sender, args, true);
                break;
            case "untrust":
                trust(sender, args, false);
                break;
            case "info":
                info(sender);
                break;
            case "list":
                list(sender);
                break;
            default:
                Util.send(sender, "&cНеизвестная подкоманда. Используйте &e/vortex help");
                break;
        }
        return true;
    }

    private void help(CommandSender sender) {
        Util.send(sender, "&d&lVortexTime &7— помощь");
        Util.send(sender, "&e/vortex trust <игрок> &7— добавить игрока в приват (стоя внутри)");
        Util.send(sender, "&e/vortex untrust <игрок> &7— убрать игрока из привата");
        Util.send(sender, "&e/vortex info &7— информация о привате, в котором вы стоите");
        Util.send(sender, "&e/vortex list &7— список ваших приватов");
        Util.send(sender, "&e/buyer &7— скупщик  &e/mystic &7— мистический сундук");
        if (sender.hasPermission("vortextime.admin")) {
            Util.send(sender, "&c/vortex giveblock <игрок> <coal|iron|diamond|netherite> [кол-во] &7— выдать блок привата");
            Util.send(sender, "&c/mystic spawn|cancel  /talisman give <игрок> <berserk|titan|phantom>");
        }
    }

    private void giveBlock(CommandSender sender, String[] args) {
        if (!sender.hasPermission("vortextime.admin")) {
            Util.send(sender, "&cУ вас нет прав на эту команду.");
            return;
        }
        if (args.length < 3) {
            Util.send(sender, "&cИспользование: &e/vortex giveblock <игрок> <coal|iron|diamond|netherite> [кол-во]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Util.send(sender, "&cИгрок &f" + args[1] + " &cне найден онлайн.");
            return;
        }
        ProtectionType type = ProtectionType.fromKey(args[2]);
        if (type == null) {
            Util.send(sender, "&cТип должен быть: &fcoal, iron, diamond, netherite");
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ex) {
                Util.send(sender, "&cКоличество должно быть числом.");
                return;
            }
        }
        ItemStack item = plugin.getRegions().createItem(type);
        item.setAmount(amount);
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
        Util.send(sender, "&aВыдано &fx" + amount + " &a" + type.getDisplayName() + " &aигроку &f" + target.getName());
        if (!sender.equals(target)) {
            Util.send(target, "&aВы получили &fx" + amount + " " + type.getDisplayName());
        }
    }

    private void trust(CommandSender sender, String[] args, boolean add) {
        if (!(sender instanceof Player)) {
            Util.send(sender, "&cЭта команда доступна только игрокам.");
            return;
        }
        Player player = (Player) sender;
        if (args.length < 2) {
            Util.send(sender, "&cИспользование: &e/vortex " + (add ? "trust" : "untrust") + " <игрок>");
            return;
        }
        RegionManager regions = plugin.getRegions();
        Region region = regions.getOwnedAt(player.getLocation(), player.getUniqueId());
        if (region == null && player.hasPermission("vortextime.bypass")) {
            region = regions.getAt(player.getLocation());
        }
        if (region == null) {
            Util.send(sender, "&cВстаньте внутрь территории своего привата.");
            return;
        }
        OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            target = Bukkit.getOfflinePlayer(args[1]);
        }
        if (!target.isOnline() && !target.hasPlayedBefore()) {
            Util.send(sender, "&cИгрок &f" + args[1] + " &cникогда не заходил на сервер.");
            return;
        }
        UUID id = target.getUniqueId();
        String name = target.getName() == null ? args[1] : target.getName();
        if (id.equals(region.getOwner())) {
            Util.send(sender, "&cВладелец уже имеет полный доступ.");
            return;
        }
        if (add) {
            if (!region.getMembers().add(id)) {
                Util.send(sender, "&eИгрок &f" + name + " &eуже добавлен в этот приват.");
                return;
            }
            Util.send(sender, "&aИгрок &f" + name + " &aдобавлен в приват " + region.getType().getDisplayName());
            if (target.isOnline() && target.getPlayer() != null) {
                Util.send(target.getPlayer(), "&aВас добавили в приват игрока &f" + player.getName());
            }
        } else {
            if (!region.getMembers().remove(id)) {
                Util.send(sender, "&eИгрок &f" + name + " &eне состоит в этом привате.");
                return;
            }
            Util.send(sender, "&aИгрок &f" + name + " &aубран из привата.");
        }
        regions.markDirty();
    }

    private void info(CommandSender sender) {
        if (!(sender instanceof Player)) {
            Util.send(sender, "&cЭта команда доступна только игрокам.");
            return;
        }
        Player player = (Player) sender;
        Region region = plugin.getRegions().getAt(player.getLocation());
        if (region == null) {
            Util.send(sender, "&7Вы не находитесь внутри привата.");
            return;
        }
        String owner = Bukkit.getOfflinePlayer(region.getOwner()).getName();
        List<String> names = new ArrayList<>();
        for (UUID id : region.getMembers()) {
            String n = Bukkit.getOfflinePlayer(id).getName();
            names.add(n == null ? id.toString().substring(0, 8) : n);
        }
        Util.send(sender, "&7Приват: " + region.getType().getDisplayName());
        Util.send(sender, "&7Владелец: &f" + (owner == null ? "???" : owner)
                + " &7| Размер: &f" + region.getType().getSizeLabel()
                + " &7| HP: &c" + region.getHp() + "/" + region.getType().getMaxHp());
        Util.send(sender, "&7Участники: &f" + (names.isEmpty() ? "нет" : String.join(", ", names)));
    }

    private void list(CommandSender sender) {
        if (!(sender instanceof Player)) {
            Util.send(sender, "&cЭта команда доступна только игрокам.");
            return;
        }
        Player player = (Player) sender;
        List<Region> owned = plugin.getRegions().getOwned(player.getUniqueId());
        if (owned.isEmpty()) {
            Util.send(sender, "&7У вас нет приватов.");
            return;
        }
        Util.send(sender, "&7Ваши приваты (&f" + owned.size() + "&7):");
        for (Region r : owned) {
            Util.send(sender, "&8▪ " + r.getType().getDisplayName() + " &7| &f" + r.getWorldName()
                    + " &eX:" + r.getX() + " Y:" + r.getY() + " Z:" + r.getZ()
                    + " &7| HP &c" + r.getHp() + "/" + r.getType().getMaxHp());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("help", "trust", "untrust", "info", "list"));
            if (sender.hasPermission("vortextime.admin")) {
                subs.add("giveblock");
            }
            return filter(subs, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && (sub.equals("giveblock") || sub.equals("trust") || sub.equals("untrust"))) {
            return filter(onlineNames(), args[1]);
        }
        if (args.length == 3 && sub.equals("giveblock")) {
            List<String> keys = new ArrayList<>();
            for (ProtectionType t : ProtectionType.values()) {
                keys.add(t.getKey());
            }
            return filter(keys, args[2]);
        }
        return new ArrayList<>();
    }

    private List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        return names;
    }

    private List<String> filter(Collection<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(lower)).collect(Collectors.toList());
    }
}
