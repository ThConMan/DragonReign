import com.smp.dragonreign.*;
import com.smp.dragonreign.effects.*;
import com.smp.dragonreign.gui.*;
import com.smp.dragonreign.store.EggDataStore;
import com.smp.dragonreign.util.Egg;
import net.milkbowl.vault.economy.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.*;
import org.bukkit.plugin.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.mockito.Mockito.*;
import static org.mockito.AdditionalAnswers.delegatesTo;

/** Runs only in the disposable Paper smoke server. Never packaged in DragonReign. */
public class EffectIntegrationSmoke extends JavaPlugin {
    int checks;
    void check(boolean ok, String why) { checks++; if (!ok) throw new AssertionError(why); }
    public void onEnable() {
        getServer().getScheduler().runTask(this, () -> {
            try { exercise(); getLogger().info("PASS: " + checks + " Paper effect integration checks"); }
            catch (Throwable ex) { getLogger().log(java.util.logging.Level.SEVERE, "EFFECT SMOKE FAILED", ex); }
            finally { getServer().shutdown(); }
        });
    }
    void exercise() throws Exception {
        DragonReign live = (DragonReign) getServer().getPluginManager().getPlugin("DragonReign");
        check(live != null && live.isEnabled(), "DragonReign starts");
        for (EggEffect effect : EggEffect.values()) check(effect.type() != null, "registered potion " + effect);
        DragonReign plugin = mock(DragonReign.class);
        Server server = mock(Server.class, delegatesTo(getServer()));
        when(plugin.getServer()).thenReturn(server);
        when(plugin.config()).thenReturn(live.config());
        when(plugin.getDataFolder()).thenReturn(new File(getDataFolder(), "ledger-" + UUID.randomUUID()));
        when(plugin.getLogger()).thenReturn(getLogger());
        EggDataStore store = mock(EggDataStore.class);
        when(plugin.store()).thenReturn(store);
        UUID id = UUID.randomUUID(), eggId = UUID.randomUUID();
        when(store.getOwner()).thenReturn(id);
        when(store.getEggId()).thenReturn(eggId);
        Player player = mock(Player.class);
        when(player.getServer()).thenReturn(server);
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getName()).thenReturn("EffectSmoke");
        when(server.getPlayer(id)).thenReturn(player);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        ItemStack egg = new ItemStack(Material.DRAGON_EGG);
        Egg.stamp(egg, eggId);
        when(inventory.getContents()).thenReturn(new ItemStack[]{egg});
        // Dispatch real Bukkit events through every loaded listener. These must remain
        // usable while the player carries the egg; the old blanket guard failed here.
        for (String command : List.of("/ah sell 100", "/trade someone", "/pv 1")) {
            var event = new org.bukkit.event.player.PlayerCommandPreprocessEvent(player, command);
            getServer().getPluginManager().callEvent(event);
            check(!event.isCancelled(), "carrier command permitted: " + command);
        }
        InventoryView marketView = mock(InventoryView.class);
        Inventory market = Bukkit.createInventory(null, 27);
        when(marketView.getPlayer()).thenReturn(player);
        when(marketView.getTopInventory()).thenReturn(market);
        when(marketView.getBottomInventory()).thenReturn(inventory);
        when(marketView.getInventory(0)).thenReturn(market);
        when(marketView.getItem(0)).thenReturn(new ItemStack(Material.DIAMOND));
        var opening = new org.bukkit.event.inventory.InventoryOpenEvent(marketView);
        getServer().getPluginManager().callEvent(opening);
        check(!opening.isCancelled(), "carrier can open virtual menu");
        var menuClick = new org.bukkit.event.inventory.InventoryClickEvent(marketView,
                org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER, 0, ClickType.LEFT,
                org.bukkit.event.inventory.InventoryAction.PICKUP_ALL);
        getServer().getPluginManager().callEvent(menuClick);
        check(!menuClick.isCancelled(), "carrier can use virtual menu");
        check(Egg.isCarrying(player), "commands and menus leave egg carried");
        Map<PotionEffectType, PotionEffect> potions = new HashMap<>();
        when(player.getPotionEffect(any())).thenAnswer(call -> potions.get(call.getArgument(0)));
        when(player.addPotionEffect(any(PotionEffect.class))).thenAnswer(call -> {
            PotionEffect effect = call.getArgument(0); potions.put(effect.getType(), effect); return true;
        });
        doAnswer(call -> { potions.remove(call.getArgument(0)); return null; }).when(player).removePotionEffect(any());
        Economy economy = mock(Economy.class);
        when(economy.withdrawPlayer(any(OfflinePlayer.class), anyDouble())).thenAnswer(call ->
                new EconomyResponse(call.getArgument(1), 5000, EconomyResponse.ResponseType.SUCCESS, null));
        getServer().getServicesManager().register(Economy.class, economy, this, ServicePriority.Highest);
        EggEffectService service = new EggEffectService(plugin);
        when(plugin.eggEffects()).thenReturn(service);
        EffectsGui gui = new EffectsGui(plugin);
        when(plugin.effectsGui()).thenReturn(gui);
        AtomicReference<Inventory> opened = new AtomicReference<>();
        when(player.openInventory(any(Inventory.class))).thenAnswer(call -> { opened.set(call.getArgument(0)); return null; });
        check(service.eligible(player), "tracked egg qualifies");
        ItemStack fake = new ItemStack(Material.DRAGON_EGG);
        when(inventory.getContents()).thenReturn(new ItemStack[]{fake});
        check(!service.eligible(player), "untagged egg rejected");
        Egg.stamp(fake, UUID.randomUUID());
        check(!service.eligible(player), "other egg id rejected");
        when(inventory.getContents()).thenReturn(new ItemStack[]{egg});
        gui.open(player);
        Inventory menu = opened.get();
        check(menu.getSize() == 27 && menu.getHolder() instanceof GuiHolder, "player menu renders");
        check(menu.getItem(10).getItemMeta().hasLore(), "effect has explanation and price");
        gui.handle(player, menu, (GuiHolder) menu.getHolder(), 10, ClickType.LEFT);
        Inventory confirmation = opened.get();
        GuiHolder quote = (GuiHolder) confirmation.getHolder();
        check(quote.type() == GuiHolder.Type.EFFECT_CONFIRM && quote.quote == 5000, "confirmation quotes cost");
        live.config().setEggEffectCost(EggEffect.SPEED, 5100);
        gui.handle(player, confirmation, quote, 11, ClickType.LEFT);
        verify(economy, never()).withdrawPlayer(any(OfflinePlayer.class), anyDouble());
        check(!service.purchases().owns(id, EggEffect.SPEED), "changed quote not purchased");
        live.config().setEggEffectCost(EggEffect.SPEED, 5000);
        service.buy(player, EggEffect.SPEED, 5000, 1);
        verify(economy, times(1)).withdrawPlayer(player, 5000);
        check(service.purchases().owns(id, EggEffect.SPEED), "Vault purchase grants unlock");
        check(potions.containsKey(EggEffect.SPEED.type()), "selected potion applied");
        service.buy(player, EggEffect.SPEED, 5000, 1);
        verify(economy, times(1)).withdrawPlayer(player, 5000);
        checks++;
        when(inventory.getContents()).thenReturn(new ItemStack[0]);
        service.run();
        check(potions.isEmpty(), "losing egg removes buff");
        service.buy(player, EggEffect.HASTE, 5000, 1);
        verify(economy, times(1)).withdrawPlayer(any(OfflinePlayer.class), anyDouble());
        checks++;
        when(inventory.getContents()).thenReturn(new ItemStack[]{egg});
        service.run();
        check(potions.containsKey(EggEffect.SPEED.type()), "returning egg resumes selection");
        service.choose(player, null);
        check(potions.isEmpty() && service.purchases().owns(id, EggEffect.SPEED), "off keeps unlock");
        PotionEffect external = new PotionEffect(EggEffect.SPEED.type(), 12000, 2);
        potions.put(external.getType(), external);
        service.choose(player, EggEffect.SPEED);
        check(potions.get(external.getType()) == external, "existing potion not overwritten");
        service.shutdown();
        check(potions.get(external.getType()) == external, "existing potion not stripped");
        potions.clear();
        service.run();
        EntityPotionEffectEvent foreign = mock(EntityPotionEffectEvent.class);
        when(foreign.getEntity()).thenReturn(player);
        when(foreign.getModifiedType()).thenReturn(EggEffect.SPEED.type());
        service.onPotionChange(foreign);
        potions.put(external.getType(), external);
        service.choose(player, null);
        check(potions.get(external.getType()) == external, "external replacement not removed");
        potions.clear();
        service.buy(player, EggEffect.HASTE, 5000, 1);
        check(potions.size() == 1 && potions.containsKey(EggEffect.HASTE.type()), "one effect at a time");
        live.config().setEggEffectsEnabled(false);
        service.run();
        check(potions.isEmpty(), "master disable clears effect");
        live.config().setEggEffectsEnabled(true);
        live.config().setEggEffectLevel(EggEffect.RESISTANCE, 99);
        check(live.config().getEggEffectLevel(EggEffect.RESISTANCE) == 2, "resistance capped");
        live.config().setEggEffectCost(EggEffect.SPEED, -1);
        check(live.config().getEggEffectCost(EggEffect.SPEED) == 0, "price cannot be negative");
        gui.openAdmin(player);
        check(opened.get().getSize() == 54 && opened.get().getItem(19).getType() == Material.GOLD_INGOT, "admin menu renders");
        when(player.hasPermission(Perms.GUI)).thenReturn(false);
        double before = live.config().getEggEffectCost(EggEffect.SPEED);
        gui.handle(player, opened.get(), (GuiHolder) opened.get().getHolder(), 19, ClickType.LEFT);
        check(before == live.config().getEggEffectCost(EggEffect.SPEED), "admin permission rechecked");
        service.shutdown();
        live.config().setEggEffectCost(EggEffect.SPEED, 5000);
        live.config().setEggEffectLevel(EggEffect.RESISTANCE, 1);
    }
}
