package ru.vortex.vortextime;

import org.bukkit.Material;

public enum ProtectionType {

    COAL("coal", Material.COAL_ORE, 11, 2, "Угольный блок привата", 0x8C8C8C, 0xE6E6E6),
    IRON("iron", Material.IRON_ORE, 21, 4, "Железный блок привата", 0xE8E8E8, 0xC27C54),
    DIAMOND("diamond", Material.DIAMOND_ORE, 31, 6, "Алмазный блок привата", 0x00F5FF, 0x4D7CFF),
    NETHERITE("netherite", Material.NETHERITE_BLOCK, 51, 10, "Незеритовый блок привата", 0x9B5DE5, 0xFF4D6D);

    private final String key;
    private final Material material;
    private final int size;
    private final int maxHp;
    private final String title;
    private final int colorFrom;
    private final int colorTo;

    ProtectionType(String key, Material material, int size, int maxHp, String title, int colorFrom, int colorTo) {
        this.key = key;
        this.material = material;
        this.size = size;
        this.maxHp = maxHp;
        this.title = title;
        this.colorFrom = colorFrom;
        this.colorTo = colorTo;
    }

    public String getKey() {
        return key;
    }

    public Material getMaterial() {
        return material;
    }

    public int getSize() {
        return size;
    }

    public int getRadius() {
        return size / 2;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public String getTitle() {
        return title;
    }

    public String getDisplayName() {
        return Util.gradient(title, colorFrom, colorTo, true);
    }

    public String getSizeLabel() {
        return size + "x" + size + "x" + size;
    }

    public static ProtectionType fromKey(String input) {
        if (input == null) {
            return null;
        }
        for (ProtectionType type : values()) {
            if (type.key.equalsIgnoreCase(input)) {
                return type;
            }
        }
        return null;
    }
}
