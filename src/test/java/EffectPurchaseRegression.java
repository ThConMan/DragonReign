import com.smp.dragonreign.effects.*;
import org.bukkit.OfflinePlayer;
import java.nio.file.*;
import java.util.UUID;
import static org.mockito.Mockito.*;

public class EffectPurchaseRegression {
    static int checks;
    static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    static class Wallet implements EffectWallet {
        boolean online = true, approve = true, uncertain;
        int debits, refunds;
        double balance = 10000;
        public boolean available() { return online; }
        public boolean withdraw(OfflinePlayer p, double n) throws Exception {
            debits++;
            if (uncertain) throw new Exception("unknown response");
            if (!approve || n > balance) return false;
            balance -= n; return true;
        }
        public boolean refund(OfflinePlayer p, double n) { refunds++; balance += n; return true; }
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory(Path.of("work"), "effect-ledger-tests-");
        OfflinePlayer player = mock(OfflinePlayer.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        Wallet wallet = new Wallet();
        Path file = dir.resolve("unlocks.yml");
        EffectPurchases ledger = new EffectPurchases(file.toFile());
        check(ledger.buy(player, EggEffect.SPEED, 5000, wallet) == EffectPurchases.Result.BOUGHT, "buy");
        check(wallet.balance == 5000 && wallet.debits == 1, "exact single charge");
        check(ledger.buy(player, EggEffect.SPEED, 5000, wallet) == EffectPurchases.Result.OWNED, "duplicate click");
        check(wallet.debits == 1, "duplicate is free");
        ledger.select(id, EggEffect.SPEED);
        ledger = new EffectPurchases(file.toFile());
        check(ledger.owns(id, EggEffect.SPEED) && ledger.selected(id).equals("SPEED"), "restart persistence");
        ledger.select(id, null);
        check(ledger.selected(id).isEmpty() && ledger.owns(id, EggEffect.SPEED), "off retains unlock");
        boolean rejected = false;
        try { ledger.select(id, EggEffect.HASTE); } catch (java.io.IOException ex) { rejected = true; }
        check(rejected, "cannot equip unowned effect");
        check(ledger.buy(player, EggEffect.HASTE, 6000, wallet) == EffectPurchases.Result.DECLINED, "insufficient money");
        check(!ledger.owns(id, EggEffect.HASTE) && wallet.balance == 5000, "failed purchase grants nothing");
        wallet.online = false;
        int debits = wallet.debits;
        check(ledger.buy(player, EggEffect.HASTE, 50, wallet) == EffectPurchases.Result.UNAVAILABLE, "no provider");
        check(wallet.debits == debits, "no provider no charge");
        check(ledger.buy(player, EggEffect.HASTE, 0, wallet) == EffectPurchases.Result.BOUGHT, "free without Vault");
        check(wallet.debits == debits, "zero price no withdrawal");
        wallet.online = true;
        for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            check(ledger.buy(player, EggEffect.RESISTANCE, invalid, wallet) == EffectPurchases.Result.UNAVAILABLE, "invalid price");
        }
        wallet.uncertain = true;
        check(ledger.buy(player, EggEffect.RESISTANCE, 10, wallet) == EffectPurchases.Result.REVIEW, "uncertain provider locks purchase");
        debits = wallet.debits;
        ledger = new EffectPurchases(file.toFile());
        check(ledger.pending(id), "pending survives restart");
        check(ledger.buy(player, EggEffect.RESISTANCE, 10, wallet) == EffectPurchases.Result.REVIEW
                && wallet.debits == debits, "pending never retries charge");
        Path corrupt = dir.resolve("corrupt.yml");
        Files.writeString(corrupt, "broken: [");
        EffectPurchases bad = new EffectPurchases(corrupt.toFile());
        check(!bad.healthy() && bad.buy(player, EggEffect.SPEED, 10, wallet) == EffectPurchases.Result.UNAVAILABLE,
                "corrupt data fails closed");
        Path blocked = dir.resolve("not-a-directory");
        Files.writeString(blocked, "file");
        EffectPurchases noDisk = new EffectPurchases(blocked.resolve("unlocks.yml").toFile());
        check(noDisk.buy(player, EggEffect.SPEED, 10, wallet) == EffectPurchases.Result.UNAVAILABLE
                && wallet.debits == debits, "cannot save intent means no debit");
        Path failing = dir.resolve("final-save.yml");
        Wallet diskFailure = new Wallet() {
            public boolean withdraw(OfflinePlayer p, double amount) throws Exception {
                boolean ok = super.withdraw(p, amount);
                Files.createDirectory(dir.resolve("final-save.yml.tmp"));
                return ok;
            }
        };
        EffectPurchases failingLedger = new EffectPurchases(failing.toFile());
        check(failingLedger.buy(player, EggEffect.SPEED, 500, diskFailure) == EffectPurchases.Result.REVIEW,
                "save failure reported");
        check(!failingLedger.owns(id, EggEffect.SPEED) && diskFailure.refunds == 1
                && diskFailure.balance == 10000, "save failure refunds once");
        check(new EffectPurchases(failing.toFile()).pending(id), "review marker retained on disk");
        System.out.println("PASS: " + checks + " effect purchase checks");
    }
}
