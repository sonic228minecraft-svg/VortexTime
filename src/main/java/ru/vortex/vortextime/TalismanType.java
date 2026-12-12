package ru.vortex.vortextime;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

public enum TalismanType {

    BERSERK("berserk", Material.TOTEM_OF_UNDYING, "Талисман Берсерка", 1001, 0xFF3B30, 0xFF9F0A,
            new Eff(PotionEffectType.INCREASE_DAMAGE, 1, 60, "Сила II"),
            new Eff(PotionEffectType.SPEED, 0, 60, "Скорость I")),
    TITAN("titan", Material.MAGMA_CREAM, "Сфера Титана", 1002, 0xFF8A00, 0xFFE066,
            new Eff(PotionEffectType.DAMAGE_RESISTANCE, 1, 60, "Сопротивление урону II"),
            new Eff(PotionEffectType.FIRE_RESISTANCE, 0, 60, "Огнеупорность")),
    PHANTOM("phantom", Material.ENDER_EYE, "Сфера Фантома", 1003, 0x7F5AF0, 0x2CB1BC,
            new Eff(PotionEffectType.INVISIBILITY, 0, 60, "Невидимость"),
            new Eff(PotionEffectType.NIGHT_VISION, 0, 260, "Ночное зрение"));

    public static final class Eff {
        private final PotionEffectType type;
        private final int amplifier;
        private final int duration;
        private final String label;

        public Eff(PotionEffectType type, int amplifier, int duration, String label) {
            this.type = type;
            this.amplifier = amplifier;
            this.duration = duration;
            this.label = label;
        }

        public PotionEffectType getType() {
            return type;
        }

        public int getAmplifier() {
            return amplifier;
        }

        public int getDuration() {
            return duration;
        }

        public String getLabel() {
            return label;
        }
    }

    private final String key;
    private final Material material;
    private final String title;
    private final int modelData;
    private final int colorFrom;
    private final int colorTo;
    private final Eff[] effects;

    TalismanType(String key, Material material, String title, int modelData, int colorFrom, int colorTo, Eff... effects) {
        this.key = key;
        this.material = material;
        this.title = title;
        this.modelData = modelData;
        this.colorFrom = colorFrom;
        this.colorTo = colorTo;
        this.effects = effects;
    }

    public String getKey() {
        return key;
    }

    public Material getMaterial() {
        return material;
    }

    public String getTitle() {
        return title;
    }

    public int getModelData() {
        return modelData;
    }

    public Eff[] getEffects() {
        return effects;
    }

    public String getDisplayName() {
        return Util.gradient(title, colorFrom, colorTo, true);
    }

    public static TalismanType fromKey(String input) {
        if (input == null) {
            return null;
        }
        for (TalismanType t : values()) {
            if (t.key.equalsIgnoreCase(input)) {
                return t;
            }
        }
        return null;
    }
}
