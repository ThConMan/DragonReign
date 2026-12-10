package com.smp.dragonreign.effects;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffectType;

/** Deliberately curated: no instant effects, invisibility, health changes or high-level resistance. */
public enum EggEffect {
    SPEED("Speed", Material.SUGAR, "Move faster.", 2),
    RESISTANCE("Resistance", Material.SHIELD, "Take less damage.", 2),
    HASTE("Haste", Material.GOLDEN_PICKAXE, "Mine faster.", 2),
    NIGHT_VISION("Night Vision", Material.GOLDEN_CARROT, "See clearly in the dark.", 1),
    FIRE_RESISTANCE("Fire Resistance", Material.MAGMA_CREAM, "Resist fire and lava damage.", 1),
    JUMP_BOOST("Jump Boost", Material.RABBIT_FOOT, "Jump higher.", 2);

    public final String label;
    public final Material icon;
    public final String description;
    public final int maxLevel;
    EggEffect(String label, Material icon, String description, int maxLevel) {
        this.label = label; this.icon = icon; this.description = description; this.maxLevel = maxLevel;
    }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    public PotionEffectType type() { return PotionEffectType.getByKey(NamespacedKey.minecraft(key())); }
}
