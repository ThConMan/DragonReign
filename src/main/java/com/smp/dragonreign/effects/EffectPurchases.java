package com.smp.dragonreign.effects;

import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

/** Main-thread, atomic local ledger. A pending payment survives a crash for staff review. */
public final class EffectPurchases {
    public enum Result { BOUGHT, OWNED, DECLINED, REVIEW, UNAVAILABLE }
    private final File file;
    private final YamlConfiguration data = new YamlConfiguration();
    private boolean healthy = true;
    public EffectPurchases(File file) {
        this.file = file;
        if (file.exists()) {
            try { data.load(file); } catch (Exception ex) { healthy = false; }
        }
    }
    private String root(UUID id) { return "players." + id; }
    public boolean healthy() { return healthy; }
    public boolean owns(UUID id, EggEffect effect) { return data.getBoolean(root(id) + ".unlocks." + effect.key()); }
    public boolean pending(UUID id) { return data.contains(root(id) + ".pending"); }
    public String selected(UUID id) { return data.getString(root(id) + ".selected", ""); }
    public void select(UUID id, EggEffect effect) throws IOException {
        if (!healthy || pending(id) || (effect != null && !owns(id, effect))) throw new IOException("Unavailable unlock");
        String path = root(id) + ".selected";
        String old = data.getString(path);
        data.set(path, effect == null ? "" : effect.name());
        try { save(); } catch (IOException ex) { data.set(path, old); throw ex; }
    }
    public Result buy(OfflinePlayer player, EggEffect effect, double price, EffectWallet wallet) {
        UUID id = player.getUniqueId();
        if (!healthy || !Double.isFinite(price) || price < 0) return Result.UNAVAILABLE;
        if (pending(id)) return Result.REVIEW;
        if (owns(id, effect)) return Result.OWNED;
        if (price > 0 && !wallet.available()) return Result.UNAVAILABLE;
        String pending = root(id) + ".pending";
        data.set(pending + ".effect", effect.name());
        data.set(pending + ".price", price);
        data.set(pending + ".started", System.currentTimeMillis());
        try { save(); } catch (IOException ex) { data.set(pending, null); return Result.UNAVAILABLE; }
        // A thrown provider call has an uncertain outcome: do not retry or refund blindly.
        try {
            if (price > 0 && !wallet.withdraw(player, price)) {
                data.set(pending, null);
                save();
                return Result.DECLINED;
            }
        } catch (Exception ex) {
            data.set(pending + ".effect", effect.name());
            data.set(pending + ".price", price);
            return Result.REVIEW;
        }
        String unlock = root(id) + ".unlocks." + effect.key();
        data.set(unlock, true);
        data.set(pending, null);
        try { save(); return Result.BOUGHT; }
        catch (IOException ex) {
            data.set(unlock, null);
            data.set(pending + ".effect", effect.name());
            data.set(pending + ".price", price);
            // Keep the durable pending marker. A refund is attempted once; staff must
            // reconcile the economy log before clearing an unresolved payment.
            try { if (price > 0) wallet.refund(player, price); } catch (Exception ignored) {}
            return Result.REVIEW;
        }
    }
    private void save() throws IOException {
        if (!healthy) throw new IOException("Effect ledger could not be loaded");
        Files.createDirectories(file.toPath().toAbsolutePath().getParent());
        Path temp = file.toPath().resolveSibling(file.getName() + ".tmp");
        data.save(temp.toFile());
        try { Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException ex) { Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
    }
}
