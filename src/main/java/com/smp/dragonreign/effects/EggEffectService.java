package com.smp.dragonreign.effects;

import com.smp.dragonreign.DragonReign;
import com.smp.dragonreign.Perms;
import com.smp.dragonreign.hook.EffectEconomyHook;
import com.smp.dragonreign.util.Egg;
import com.smp.dragonreign.util.Msg;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.io.File;
import java.io.IOException;
import java.util.*;

/** One active choice for the actual carrier. No world scans and no permanent potion grants. */
public final class EggEffectService implements Listener, Runnable {
    private final DragonReign plugin;
    private final EffectPurchases purchases;
    private final EffectWallet wallet;
    private final Map<UUID, PotionEffectType> applied = new HashMap<>();
    private UUID mutationPlayer;
    public EggEffectService(DragonReign plugin) {
        this.plugin = plugin;
        purchases = new EffectPurchases(new File(plugin.getDataFolder(), "effect-unlocks.yml"));
        wallet = new EffectEconomyHook(plugin.getServer());
        if (!purchases.healthy()) plugin.getLogger().severe("Effect unlock file could not be loaded; purchases are locked.");
    }
    public EffectPurchases purchases() { return purchases; }
    public String unavailable() {
        if (!plugin.config().isEggEffectsEnabled()) return "Egg effects are turned off.";
        if (plugin.getServer().getPluginManager().isPluginEnabled("DragonEggEffects"))
            return "Egg effects are waiting for an admin to finish setup.";
        if (!purchases.healthy()) return "Egg effects need an admin's attention.";
        return null;
    }
    public boolean eligible(Player player) {
        if (!player.isOnline() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                || !player.hasPermission(Perms.EFFECTS)
                || !player.getUniqueId().equals(plugin.store().getOwner())
                || plugin.store().getLocation() != null) return false;
        UUID id = plugin.store().getEggId();
        if (id == null) return false;
        for (ItemStack item : player.getInventory().getContents()) {
            if (id.equals(Egg.idOf(item))) return true;
        }
        return id.equals(Egg.idOf(player.getItemOnCursor()));
    }
    public EggEffect selected(UUID id) {
        try { return EggEffect.valueOf(purchases.selected(id)); }
        catch (IllegalArgumentException ex) { return null; }
    }
    public void message(Player player, String text) {
        player.sendMessage(Msg.prefixed(plugin.config().getPrefix(), text));
    }
    public boolean canChoose(Player player) {
        String unavailable = unavailable();
        if (unavailable != null) { message(player, "<red>" + unavailable + "</red>"); return false; }
        if (!eligible(player)) { message(player, "<red>You must carry the tracked Dragon Egg to choose an effect.</red>"); return false; }
        if (purchases.pending(player.getUniqueId())) {
            message(player, "<red>Your purchase needs staff review. You will not be charged again.</red>"); return false;
        }
        return true;
    }
    public boolean choose(Player player, EggEffect effect) {
        if (effect != null && (!canChoose(player) || !plugin.config().isEggEffectEnabled(effect))) return false;
        try {
            purchases.select(player.getUniqueId(), effect);
            clear(player);
            run();
            return true;
        } catch (IOException ex) { message(player, "<red>Your choice could not be saved. Please contact an admin.</red>"); return false; }
    }
    public void buy(Player player, EggEffect effect, double quote, int level) {
        if (!canChoose(player)) return;
        if (!plugin.config().isEggEffectEnabled(effect)
                || Double.compare(quote, plugin.config().getEggEffectCost(effect)) != 0
                || level != plugin.config().getEggEffectLevel(effect)) {
            message(player, "<yellow>This offer changed. Open the menu again to see the new settings.</yellow>"); return;
        }
        EffectPurchases.Result result = purchases.buy(player, effect, quote, wallet);
        switch (result) {
            case BOUGHT, OWNED -> {
                if (result == EffectPurchases.Result.BOUGHT)
                    plugin.getLogger().info("Effect unlocked: " + player.getUniqueId() + " / " + effect + " / " + quote);
                if (choose(player, effect)) message(player, "<green>" + effect.label + " selected. It works while you carry the egg.</green>");
            }
            case DECLINED -> message(player, "<red>Payment was declined. Check your balance; nothing was unlocked.</red>");
            case UNAVAILABLE -> message(player, "<red>The shop is unavailable. No payment was taken.</red>");
            case REVIEW -> {
                message(player, "<red>Your purchase needs staff review. Do not pay again.</red>");
                plugin.getLogger().severe("Review effect payment for " + player.getUniqueId() + ": " + effect + " / " + quote);
                plugin.inbox().post(com.smp.dragonreign.inbox.Severity.WARN, "Effect purchase needs review",
                        "Check the economy log and effect-unlocks.yml for " + player.getUniqueId()
                                + " before resolving the pending " + effect + " purchase (" + quote + ").", player.getUniqueId());
                plugin.saveAsync();
            }
        }
    }
    @Override public void run() {
        Player carrier = plugin.store().getOwner() == null ? null : plugin.getServer().getPlayer(plugin.store().getOwner());
        EggEffect chosen = carrier == null ? null : selected(carrier.getUniqueId());
        boolean valid = unavailable() == null && carrier != null && eligible(carrier)
                && chosen != null && plugin.config().isEggEffectEnabled(chosen)
                && purchases.owns(carrier.getUniqueId(), chosen) && !purchases.pending(carrier.getUniqueId());
        for (UUID id : new ArrayList<>(applied.keySet())) {
            if (!valid || !id.equals(carrier.getUniqueId()) || applied.get(id) != chosen.type()) {
                Player old = plugin.getServer().getPlayer(id);
                if (old != null) clear(old); else applied.remove(id);
            }
        }
        if (!valid || chosen.type() == null) return;
        PotionEffectType type = chosen.type();
        PotionEffect current = carrier.getPotionEffect(type);
        // A potion, beacon or other plugin owns this effect. Leave it alone, regardless
        // of strength; it will expire naturally and then our selection may resume.
        if (current != null && applied.get(carrier.getUniqueId()) != type) return;
        mutationPlayer = carrier.getUniqueId();
        try {
            // Night vision flickers when its remaining duration is under ten seconds.
            if (carrier.addPotionEffect(new PotionEffect(type, chosen == EggEffect.NIGHT_VISION ? 300 : 60,
                    plugin.config().getEggEffectLevel(chosen) - 1, true, false, true)))
                applied.put(carrier.getUniqueId(), type);
        } finally { mutationPlayer = null; }
    }
    private void clear(Player player) {
        PotionEffectType type = applied.remove(player.getUniqueId());
        if (type == null) return;
        mutationPlayer = player.getUniqueId();
        try { player.removePotionEffect(type); } finally { mutationPlayer = null; }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionChange(EntityPotionEffectEvent event) {
        UUID id = event.getEntity().getUniqueId();
        if (!id.equals(mutationPlayer) && applied.get(id) == event.getModifiedType()) applied.remove(id);
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) { clear(event.getPlayer()); }
    public void shutdown() {
        for (UUID id : new ArrayList<>(applied.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) clear(player);
        }
        applied.clear();
    }
}
