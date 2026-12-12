package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TalismanManager implements Listener {

    private final VortexTimePlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, TalismanType> active = new HashMap<>();
    private BukkitTask task;

    public TalismanManager(VortexTimePlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "talisman");
    }

    public void start() {
        task = new BukkitRunnable() {
            @Override
            public void run() {
                tickAll();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Map.Entry<UUID, TalismanType> entry : new HashMap<>(active).entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null) {
                removeEffects(p, entry.getValue());
            }
        }
        active.clear();
    }

    public ItemStack create(TalismanType type) {
        ItemStack item = new ItemStack(type.getMaterial());
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(type.getDisplayName());
        meta.setCustomModelData(type.getModelData());
        List<String> lore = new ArrayList<>();
        lore.add(Util.color("&8&m                              "));
        lore.add(Util.color("&7Держите в &eлевой руке&7, чтобы получить:"));
        for (TalismanType.Eff eff : type.getEffects()) {
            lore.add(Util.color("&8▪ &f" + eff.getLabel()));
        }
        lore.add("");
        lore.add(Util.color("&dЭксклюзив VortexTime"));
        meta.setLore(lore);
        meta.addEnchant(Enchantment.LUCK, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public TalismanType getType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String value = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return TalismanType.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void tickAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead()) {
                continue;
            }
            TalismanType now = getType(p.getInventory().getItemInOffHand());
            TalismanType prev = active.get(p.getUniqueId());
            if (prev != null && prev != now) {
                removeEffects(p, prev);
                active.remove(p.getUniqueId());
            }
            if (now != null) {
                applyEffects(p, now);
                active.put(p.getUniqueId(), now);
            }
        }
    }

    private void applyEffects(Player p, TalismanType type) {
        for (TalismanType.Eff eff : type.getEffects()) {
            p.addPotionEffect(new PotionEffect(eff.getType(), eff.getDuration(), eff.getAmplifier(), true, false, true), true);
        }
    }

    private void removeEffects(Player p, TalismanType type) {
        for (TalismanType.Eff eff : type.getEffects()) {
            PotionEffect current = p.getPotionEffect(eff.getType());
            if (current != null && current.getAmplifier() == eff.getAmplifier() && current.getDuration() <= eff.getDuration()) {
                p.removePotionEffect(eff.getType());
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        TalismanType prev = active.remove(e.getPlayer().getUniqueId());
        if (prev != null) {
            removeEffects(e.getPlayer(), prev);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player)) {
            return;
        }
        Player p = (Player) e.getEntity();
        ItemStack main = p.getInventory().getItemInMainHand();
        ItemStack off = p.getInventory().getItemInOffHand();
        ItemStack used = null;
        if (main.getType() == Material.TOTEM_OF_UNDYING) {
            used = main;
        } else if (off.getType() == Material.TOTEM_OF_UNDYING) {
            used = off;
        }
        if (used != null && getType(used) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (getType(e.getItem()) != null) {
            e.setUseItemInHand(Event.Result.DENY);
        }
    }
}
