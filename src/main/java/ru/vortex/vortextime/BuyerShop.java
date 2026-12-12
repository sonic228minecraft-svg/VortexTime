package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BuyerShop implements Listener {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16};
    private static final int BALANCE_SLOT = 22;
    private static final int CLOSE_SLOT = 26;
    private static final Map<Material, String> NAMES = new HashMap<>();

    static {
        NAMES.put(Material.ROTTEN_FLESH, "Гнилая плоть");
        NAMES.put(Material.BONE, "Кость");
        NAMES.put(Material.GUNPOWDER, "Порох");
        NAMES.put(Material.BLAZE_ROD, "Огненный стержень");
        NAMES.put(Material.ENDER_PEARL, "Жемчуг Края");
        NAMES.put(Material.DIAMOND, "Алмаз");
        NAMES.put(Material.NETHERITE_SCRAP, "Незеритовый лом");
    }

    private static final class BuyerHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final VortexTimePlugin plugin;
    private final Map<Integer, Material> slotMap = new LinkedHashMap<>();
    private final Map<Material, Double> prices = new LinkedHashMap<>();
    private final String title = Util.gradient("Скупщик VortexTime", 0x8A2BE2, 0x00D4FF, true);

    public BuyerShop(VortexTimePlugin plugin) {
        this.plugin = plugin;
        loadPrices();
    }

    private void loadPrices() {
        slotMap.clear();
        prices.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("buyer.prices");
        if (section == null) {
            return;
        }
        int index = 0;
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            double price = section.getDouble(key, 0.0);
            if (material == null || price <= 0.0 || index >= SLOTS.length) {
                continue;
            }
            prices.put(material, price);
            slotMap.put(SLOTS[index++], material);
        }
    }

    public void open(Player player) {
        BuyerHolder holder = new BuyerHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.inventory = inv;

        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        fm.setDisplayName(" ");
        filler.setItemMeta(fm);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }

        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta cm = close.getItemMeta();
        cm.setDisplayName(Util.color("&c&lЗакрыть"));
        close.setItemMeta(cm);
        inv.setItem(CLOSE_SLOT, close);

        refresh(player, inv);
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, SoundCategory.MASTER, 0.8f, 1.2f);
    }

    private void refresh(Player player, Inventory inv) {
        for (Map.Entry<Integer, Material> entry : slotMap.entrySet()) {
            inv.setItem(entry.getKey(), icon(player, entry.getValue(), prices.get(entry.getValue())));
        }
        ItemStack balance = new ItemStack(Material.GOLD_INGOT);
        ItemMeta meta = balance.getItemMeta();
        meta.setDisplayName(Util.color("&6&lВаш баланс"));
        List<String> lore = new ArrayList<>();
        lore.add(Util.color("&a" + plugin.getEconomy().format(plugin.getEconomy().getBalance(player))));
        lore.add(Util.color(plugin.getEconomy().isVault() ? "&8Экономика: Vault" : "&8Экономика: внутренний баланс"));
        meta.setLore(lore);
        balance.setItemMeta(meta);
        inv.setItem(BALANCE_SLOT, balance);
    }

    private ItemStack icon(Player player, Material material, double price) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(Util.color("&f&l" + nameOf(material)));
        List<String> lore = new ArrayList<>();
        lore.add(Util.color("&8&m                          "));
        lore.add(Util.color("&7Цена за 1 шт: &a" + Util.money(price)));
        lore.add(Util.color("&7У вас в инвентаре: &e" + count(player, material)));
        lore.add("");
        lore.add(Util.color("&e▶ ЛКМ &7— продать &f1 шт."));
        lore.add(Util.color("&e▶ ПКМ &7— продать &f64 шт."));
        lore.add(Util.color("&e▶ Shift + клик &7— продать &fвсё"));
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private String nameOf(Material material) {
        String name = NAMES.get(material);
        if (name != null) {
            return name;
        }
        String s = material.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private int count(Player player, Material material) {
        int total = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && item.getType() == material && !item.hasItemMeta()) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private void take(Player player, Material material, int amount) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        int left = amount;
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material || item.hasItemMeta()) {
                continue;
            }
            if (item.getAmount() <= left) {
                left -= item.getAmount();
                contents[i] = null;
            } else {
                item.setAmount(item.getAmount() - left);
                left = 0;
            }
        }
        player.getInventory().setStorageContents(contents);
    }

    private void sell(Player player, Material material, int requested, Inventory inv) {
        double price = prices.getOrDefault(material, 0.0);
        int amount = Math.min(requested, count(player, material));
        if (price <= 0.0 || amount <= 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 1f, 1f);
            Util.actionBar(player, "&c✖ У вас нет &f" + nameOf(material));
            return;
        }
        double total = price * amount;
        if (!plugin.getEconomy().deposit(player, total)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 1f, 1f);
            Util.send(player, "&cНе удалось зачислить деньги. Обратитесь к администрации.");
            return;
        }
        take(player, material, amount);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.MASTER, 1f, 1.3f);
        Util.send(player, "&7Продано &fx" + amount + " " + nameOf(material) + " &7за &a" + Util.money(total));
        refresh(player, inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof BuyerHolder)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player) || e.getClickedInventory() == null || e.getClickedInventory() != top) {
            return;
        }
        Player player = (Player) e.getWhoClicked();
        int slot = e.getSlot();
        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        Material material = slotMap.get(slot);
        if (material == null) {
            return;
        }
        int amount;
        if (e.isShiftClick()) {
            amount = Integer.MAX_VALUE;
        } else if (e.isRightClick()) {
            amount = 64;
        } else {
            amount = 1;
        }
        sell(player, material, amount, top);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof BuyerHolder) {
            e.setCancelled(true);
        }
    }
}
