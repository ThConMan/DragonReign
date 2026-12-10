package com.artillexstudios.axauctions.api.events;

import org.bukkit.event.Event;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/** Minimal fixture for the published optional API contract; never packaged. */
public class AxAuctionsPreSellEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final ItemStack item;
    private boolean cancelled;
    public AxAuctionsPreSellEvent(ItemStack item) { super(true); this.item = item; }
    public ItemStack getItem() { return item; }
    public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
    public boolean isCancelled() { return cancelled; }
    public void setCancelled(boolean value) { cancelled = value; }
}
