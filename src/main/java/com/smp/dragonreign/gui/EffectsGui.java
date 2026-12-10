package com.smp.dragonreign.gui;

import com.smp.dragonreign.DragonReign;
import com.smp.dragonreign.Perms;
import com.smp.dragonreign.effects.EggEffect;
import com.smp.dragonreign.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import java.util.Locale;

/** Separate browsing, payment confirmation and staff settings screens. */
public final class EffectsGui {
    private static final int[] SLOTS = {10, 11, 12, 14, 15, 16};
    private final DragonReign plugin;
    public EffectsGui(DragonReign plugin) { this.plugin = plugin; }
    private Inventory create(GuiHolder holder, int size, String title) {
        Inventory inv = Bukkit.createInventory(holder, size, Msg.mm("<dark_purple>" + title + "</dark_purple>"));
        holder.attach(inv);
        for (int i = 0; i < size; i++) inv.setItem(i, Items.filler());
        return inv;
    }
    public static String price(double cost) { return String.format(Locale.US, "%,.2f", cost); }
    private void button(Inventory inv, int slot, Material material, String title, String... lore) {
        inv.setItem(slot, Items.of(material, Msg.mm(title),
                java.util.Arrays.stream(lore).map(line -> Msg.mm("<gray>" + line + "</gray>")).toList()));
    }
    public void open(Player player) {
        if (!player.hasPermission(Perms.EFFECTS) || !plugin.eggEffects().canChoose(player)) return;
        Inventory inv = create(new GuiHolder(GuiHolder.Type.EFFECTS, 0), 27, "Dragon Egg Effects");
        for (int i = 0; i < EggEffect.values().length; i++) {
            EggEffect effect = EggEffect.values()[i];
            boolean enabled = plugin.config().isEggEffectEnabled(effect);
            boolean owned = plugin.eggEffects().purchases().owns(player.getUniqueId(), effect);
            boolean selected = plugin.eggEffects().selected(player.getUniqueId()) == effect;
            button(inv, SLOTS[i], enabled ? effect.icon : Material.GRAY_DYE,
                    "<light_purple>" + effect.label + " " + plugin.config().getEggEffectLevel(effect) + "</light_purple>",
                    effect.description,
                    !enabled ? "Unavailable" : selected ? "Selected" : owned ? "Unlocked — click to select"
                            : "Unlock: " + price(plugin.config().getEggEffectCost(effect)) + " coins",
                    "One effect at a time. Only while carrying the egg.",
                    owned ? "Switching unlocked effects is free." : "Pay once. This unlock stays with you.");
        }
        button(inv, 22, Material.MILK_BUCKET, "<yellow>Turn Effect Off</yellow>", "Keep your unlocks. Remove the egg effect.");
        button(inv, 26, Material.BARRIER, "<red>Close</red>");
        player.openInventory(inv);
    }
    private void confirm(Player player, EggEffect effect) {
        GuiHolder holder = new GuiHolder(GuiHolder.Type.EFFECT_CONFIRM, 0);
        holder.effect = effect;
        holder.quote = plugin.config().getEggEffectCost(effect);
        holder.level = plugin.config().getEggEffectLevel(effect);
        holder.expiresAt = System.currentTimeMillis() + 30_000;
        Inventory inv = create(holder, 27, "Confirm Effect Unlock");
        button(inv, 13, effect.icon, "<light_purple>" + effect.label + " " + holder.level + "</light_purple>",
                effect.description, "Cost: " + price(holder.quote) + " coins", "A permanent unlock for your player.",
                "Only works while you carry the tracked egg.", "Admins may change or disable effects later.");
        button(inv, 11, Material.LIME_CONCRETE, "<green>Pay " + price(holder.quote) + " coins</green>", "Unlock and select this effect.");
        button(inv, 15, Material.RED_CONCRETE, "<red>Cancel</red>", "Go back without paying.");
        player.openInventory(inv);
    }
    public void openAdmin(Player player) {
        if (!player.hasPermission(Perms.GUI)) return;
        Inventory inv = create(new GuiHolder(GuiHolder.Type.EFFECT_ADMIN, 0), 54, "Egg Effect Settings");
        button(inv, 4, plugin.config().isEggEffectsEnabled() ? Material.LIME_WOOL : Material.RED_WOOL,
                "<white>Egg Effects: " + (plugin.config().isEggEffectsEnabled() ? "ON" : "OFF") + "</white>",
                "Click to toggle. Purchases are permanent unlocks.",
                "Requires Vault and an economy for paid unlocks.",
                plugin.getServer().getPluginManager().isPluginEnabled("DragonEggEffects")
                        ? "Setup blocked: remove DragonEggEffects and restart." : "One selected effect per carrier.");
        for (int i = 0; i < EggEffect.values().length; i++) {
            EggEffect effect = EggEffect.values()[i];
            int slot = SLOTS[i];
            button(inv, slot, effect.icon, "<light_purple>" + effect.label + "</light_purple>",
                    "Enabled: " + plugin.config().isEggEffectEnabled(effect), "Click to toggle availability.");
            button(inv, slot + 9, Material.GOLD_INGOT, "<gold>Cost: " + price(plugin.config().getEggEffectCost(effect)) + "</gold>",
                    "Left +100 / Right -100 coins", "Shift: change by 1,000 coins", "Zero is free. Changes affect new purchases.");
            button(inv, slot + 18, Material.EXPERIENCE_BOTTLE,
                    "<aqua>Level: " + plugin.config().getEggEffectLevel(effect) + "</aqua>",
                    "Left +1 / Right -1", "Allowed: 1 to " + effect.maxLevel, "Changes also apply to existing unlocks.");
        }
        button(inv, 49, Material.ARROW, "<yellow>Back to Settings</yellow>");
        player.openInventory(inv);
    }
    public void handle(Player player, Inventory inv, GuiHolder holder, int slot, ClickType click) {
        if (click != ClickType.LEFT && click != ClickType.RIGHT
                && click != ClickType.SHIFT_LEFT && click != ClickType.SHIFT_RIGHT) return;
        if (holder.type() == GuiHolder.Type.EFFECT_ADMIN) {
            if (!player.hasPermission(Perms.GUI)) { player.closeInventory(); return; }
            if (slot == 49) { plugin.configGui().open(player); return; }
            if (slot == 4) plugin.config().setEggEffectsEnabled(!plugin.config().isEggEffectsEnabled());
            for (int i = 0; i < EggEffect.values().length; i++) {
                EggEffect effect = EggEffect.values()[i];
                if (slot == SLOTS[i]) plugin.config().setEggEffectEnabled(effect, !plugin.config().isEggEffectEnabled(effect));
                int sign = click.isRightClick() ? -1 : 1;
                if (slot == SLOTS[i] + 9) plugin.config().setEggEffectCost(effect,
                        plugin.config().getEggEffectCost(effect) + sign * (click.isShiftClick() ? 1000 : 100));
                if (slot == SLOTS[i] + 18) plugin.config().setEggEffectLevel(effect,
                        plugin.config().getEggEffectLevel(effect) + sign);
            }
            plugin.eggEffects().run();
            openAdmin(player);
            return;
        }
        if (!player.hasPermission(Perms.EFFECTS)) { player.closeInventory(); return; }
        if (slot == 26) { player.closeInventory(); return; }
        if (holder.type() == GuiHolder.Type.EFFECT_CONFIRM) {
            if (slot == 15) { open(player); return; }
            if (slot != 11 || holder.effect == null) return;
            player.closeInventory();
            if (System.currentTimeMillis() > holder.expiresAt) {
                plugin.eggEffects().message(player, "<yellow>This offer expired. Open /dr effects again.</yellow>"); return;
            }
            plugin.eggEffects().buy(player, holder.effect, holder.quote, holder.level);
            return;
        }
        if (slot == 22) { plugin.eggEffects().choose(player, null); player.closeInventory(); return; }
        if (!plugin.eggEffects().canChoose(player)) { player.closeInventory(); return; }
        for (int i = 0; i < EggEffect.values().length; i++) {
            if (slot != SLOTS[i]) continue;
            EggEffect effect = EggEffect.values()[i];
            if (!plugin.config().isEggEffectEnabled(effect)) return;
            if (plugin.eggEffects().purchases().owns(player.getUniqueId(), effect)) {
                if (plugin.eggEffects().choose(player, effect)) open(player);
            } else confirm(player, effect);
        }
    }
}
