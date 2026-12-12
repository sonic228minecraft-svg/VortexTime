package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class Region {

    private final UUID id;
    private final UUID owner;
    private final String world;
    private final int x;
    private final int y;
    private final int z;
    private final ProtectionType type;
    private int hp;
    private final Set<UUID> members = new LinkedHashSet<>();

    public Region(UUID id, UUID owner, String world, int x, int y, int z, ProtectionType type, int hp) {
        this.id = id;
        this.owner = owner;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.type = type;
        this.hp = hp;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwner() {
        return owner;
    }

    public String getWorldName() {
        return world;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public ProtectionType getType() {
        return type;
    }

    public int getHp() {
        return hp;
    }

    public void setHp(int hp) {
        this.hp = hp;
    }

    public Set<UUID> getMembers() {
        return members;
    }

    public boolean isOwner(UUID uuid) {
        return owner.equals(uuid);
    }

    public boolean isMember(UUID uuid) {
        return owner.equals(uuid) || members.contains(uuid);
    }

    public boolean contains(Location loc) {
        if (loc == null || loc.getWorld() == null || !loc.getWorld().getName().equals(world)) {
            return false;
        }
        int r = type.getRadius();
        return Math.abs(loc.getBlockX() - x) <= r
                && Math.abs(loc.getBlockY() - y) <= r
                && Math.abs(loc.getBlockZ() - z) <= r;
    }

    public boolean overlaps(String worldName, int cx, int cy, int cz, int radius) {
        if (!world.equals(worldName)) {
            return false;
        }
        int sum = type.getRadius() + radius;
        return Math.abs(cx - x) <= sum && Math.abs(cy - y) <= sum && Math.abs(cz - z) <= sum;
    }

    public boolean isCenter(Block block) {
        return block.getWorld().getName().equals(world)
                && block.getX() == x && block.getY() == y && block.getZ() == z;
    }

    public Location getCenter() {
        World w = Bukkit.getWorld(world);
        if (w == null) {
            return null;
        }
        return new Location(w, x + 0.5, y + 0.5, z + 0.5);
    }
}
