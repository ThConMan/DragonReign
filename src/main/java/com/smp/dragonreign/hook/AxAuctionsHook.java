package com.smp.dragonreign.hook;

import com.smp.dragonreign.DragonReign;
import com.smp.dragonreign.util.Egg;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/** Optional API hook; no AxAuctions classes are bundled or required to start. */
public final class AxAuctionsHook {
    private AxAuctionsHook() {}

    public static void register(DragonReign plugin) {
        Plugin auctions = plugin.getServer().getPluginManager().getPlugin("AxAuctions");
        if (auctions == null || !auctions.isEnabled()) return;
        try {
            Class<? extends Event> type = Class.forName(
                    "com.artillexstudios.axauctions.api.events.AxAuctionsPreSellEvent",
                    true, auctions.getClass().getClassLoader()).asSubclass(Event.class);
            if (!Cancellable.class.isAssignableFrom(type)) {
                throw new IllegalStateException("Pre-sale event is not cancellable");
            }
            Method getItem = type.getMethod("getItem");
            plugin.getServer().getPluginManager().registerEvent(type, new Listener() {},
                    EventPriority.HIGHEST, (listener, event) -> {
                        if (!type.isInstance(event)) return;
                        try {
                            ItemStack item = (ItemStack) getItem.invoke(event);
                            // Inspect the sale item, not the player's hand: AxAuctions may
                            // already have removed it. No world/player access: this event
                            // can be async. Eggs must never enter auction persistence,
                            // including admin/bypass sales and when container rules are off.
                            if (Egg.isDragonEgg(item) || Egg.bundleContainsDragonEgg(item)) {
                                ((Cancellable) event).setCancelled(true);
                            }
                        } catch (ReflectiveOperationException | ClassCastException ex) {
                            ((Cancellable) event).setCancelled(true);
                            throw new EventException(ex);
                        }
                    }, plugin, true);
            plugin.getLogger().info("AxAuctions pre-sale egg protection enabled.");
        } catch (ReflectiveOperationException | IllegalStateException | ClassCastException | LinkageError ex) {
            plugin.getLogger().severe("AxAuctions egg hook could not load. Add DRAGON_EGG to "
                    + "AxAuctions blacklist-items before allowing auctions: " + ex.getMessage());
        }
    }
}
