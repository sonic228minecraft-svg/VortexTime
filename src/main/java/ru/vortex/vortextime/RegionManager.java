package ru.vortex.vortextime;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class RegionManager {

    private final VortexTimePlugin plugin;
    private final File file;
    private final NamespacedKey typeKey;
    private final Map<UUID, Region> regions = new LinkedHashMap<>();
    private boolean dirty;

    public RegionManager(VortexTimePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "regions.yml");
        this.typeKey = new NamespacedKey(plugin, "protect_type");
    }

    public int size() {
        return regions.size();
    }

    public void markDirty() {
        dirty = true;
    }

    public void load() {
        regions.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yml.getConfigurationSection("regions");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            try {
                UUID id = UUID.fromString(key);
                UUID owner = UUID.fromString(s.getString("owner", ""));
                ProtectionType type = ProtectionType.valueOf(s.getString("type", "COAL"));
                String world = s.getString("world", "world");
                Region region = new Region(id, owner, world, s.getInt("x"), s.getInt("y"), s.getInt("z"),
                        type, Math.max(1, s.getInt("hp", type.getMaxHp())));
                for (String m : s.getStringList("members")) {
                    region.getMembers().add(UUID.fromString(m));
                }
                regions.put(id, region);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Skipping invalid region entry '" + key + "' in regions.yml");
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Region r : regions.values()) {
            String path = "regions." + r.getId() + ".";
            yml.set(path + "owner", r.getOwner().toString());
            yml.set(path + "world", r.getWorldName());
            yml.set(path + "x", r.getX());
            yml.set(path + "y", r.getY());
            yml.set(path + "z", r.getZ());
            yml.set(path + "type", r.getType().name());
            yml.set(path + "hp", r.getHp());
            List<String> members = new ArrayList<>();
            for (UUID m : r.getMembers()) {
                members.add(m.toString());
            }
            yml.set(path + "members", members);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save regions.yml", ex);
        }
    }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public void add(Region region) {
        regions.put(region.getId(), region);
        dirty = true;
    }

    public void remove(Region region) {
        regions.remove(region.getId());
        dirty = true;
    }

    public Region getAt(Location loc) {
        for (Region r : regions.values()) {
            if (r.contains(loc)) {
                return r;
            }
        }
        return null;
    }

    public Region getOwnedAt(Location loc, UUID owner) {
        for (Region r : regions.values()) {
            if (r.isOwner(owner) && r.contains(loc)) {
                return r;
            }
        }
        return null;
    }

    public Region getBlocking(Location loc, UUID uuid) {
        for (Region r : regions.values()) {
            if (r.contains(loc) && !r.isMember(uuid)) {
                return r;
            }
        }
        return null;
    }

    public Region getByCenter(Block block) {
        for (Region r : regions.values()) {
            if (r.isCenter(block)) {
                return r;
            }
        }
        return null;
    }

    public List<Region> findOverlapping(String world, int x, int y, int z, int radius) {
        List<Region> result = new ArrayList<>();
        for (Region r : regions.values()) {
            if (r.overlaps(world, x, y, z, radius)) {
                result.add(r);
            }
        }
        return result;
    }

    public List<Region> getOwned(UUID owner) {
        List<Region> result = new ArrayList<>();
        for (Region r : regions.values()) {
            if (r.isOwner(owner)) {
                result.add(r);
            }
        }
        return result;
    }

    public ItemStack createItem(ProtectionType type) {
        ItemStack item = new ItemStack(type.getMaterial());
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(type.getDisplayName());
        List<String> lore = new ArrayList<>();
        lore.add(Util.color("&8&m                              "));
        lore.add(Util.color("&7Размер привата: &f" + type.getSizeLabel()));
        lore.add(Util.color("&7Прочность: &c" + type.getMaxHp() + " HP"));
        lore.add(Util.color("&7Взрыв TNT / кристалла: &c-1 HP"));
        lore.add("");
        lore.add(Util.color("&dПоставьте блок, чтобы создать приват"));
        lore.add(Util.color("&8VortexTime"));
        meta.setLore(lore);
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public ProtectionType getType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        String value = pdc.get(typeKey, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return ProtectionType.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
