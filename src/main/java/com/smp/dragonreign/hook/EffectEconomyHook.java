package com.smp.dragonreign.hook;

import com.smp.dragonreign.effects.EffectWallet;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Optional Vault bridge. Never uses console commands to move money. */
public final class EffectEconomyHook implements EffectWallet {
    private final Server server;
    public EffectEconomyHook(Server server) { this.server = server; }
    private Class<?> api() throws ClassNotFoundException {
        return Class.forName("net.milkbowl.vault.economy.Economy");
    }
    private Object provider() throws ClassNotFoundException {
        RegisteredServiceProvider<?> registration = server.getServicesManager().getRegistration(api());
        return registration == null ? null : registration.getProvider();
    }
    public boolean available() {
        try { return provider() != null; } catch (ClassNotFoundException | LinkageError ex) { return false; }
    }
    private boolean transact(String method, OfflinePlayer player, double amount) throws Exception {
        if (!Double.isFinite(amount) || amount < 0) return false;
        Object economy = provider();
        if (economy == null) return false;
        Object result = api().getMethod(method, OfflinePlayer.class, double.class).invoke(economy, player, amount);
        return (boolean) result.getClass().getMethod("transactionSuccess").invoke(result);
    }
    public boolean withdraw(OfflinePlayer player, double amount) throws Exception {
        return transact("withdrawPlayer", player, amount);
    }
    public boolean refund(OfflinePlayer player, double amount) throws Exception {
        return transact("depositPlayer", player, amount);
    }
}
