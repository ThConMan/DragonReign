package com.smp.dragonreign.effects;

import org.bukkit.OfflinePlayer;

/** Transactions return success only when the economy provider confirms the operation. */
public interface EffectWallet {
    boolean available();
    boolean withdraw(OfflinePlayer player, double amount) throws Exception;
    boolean refund(OfflinePlayer player, double amount) throws Exception;
}
