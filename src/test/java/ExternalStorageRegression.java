import com.smp.dragonreign.DragonReign;
import com.smp.dragonreign.config.ConfigManager;
import com.smp.dragonreign.hook.AxAuctionsHook;
import com.smp.dragonreign.listener.ContainerProtectionListener;
import com.artillexstudios.axauctions.api.events.AxAuctionsPreSellEvent;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.plugin.*;
import org.mockito.ArgumentCaptor;
import java.util.List;
import java.util.logging.Logger;
import static org.mockito.Mockito.*;

public class ExternalStorageRegression {
    private static int assertions;
    static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    static ItemStack item(Material material) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        return item;
    }
    public static void main(String[] args) throws Exception {
        // Messaging is unrelated to the protection decision and needs a running Paper server.
        var messages = mockStatic(com.smp.dragonreign.util.Msg.class);
        DragonReign plugin = mock(DragonReign.class);
        ConfigManager config = mock(ConfigManager.class);
        Server server = mock(Server.class);
        PluginManager manager = mock(PluginManager.class);
        when(plugin.config()).thenReturn(config);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(server.getPluginManager()).thenReturn(manager);
        when(config.isNoContainers()).thenReturn(true);
        Player player = mock(Player.class);
        when(player.getServer()).thenReturn(server);
        PlayerInventory inventory = mock(PlayerInventory.class);
        InventoryView view = mock(InventoryView.class);
        Inventory top = mock(Inventory.class);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getOpenInventory()).thenReturn(view);
        when(view.getTopInventory()).thenReturn(top);
        when(top.getType()).thenReturn(InventoryType.CHEST);
        when(view.getType()).thenReturn(InventoryType.CHEST);
        ItemStack egg = item(Material.DRAGON_EGG);
        when(inventory.getContents()).thenReturn(new ItemStack[]{egg});
        ContainerProtectionListener listener = new ContainerProtectionListener(plugin);
        when(view.getBottomInventory()).thenReturn(inventory);
        ItemStack diamond = item(Material.DIAMOND);
        // Carry the egg in a different slot: ordinary menu actions must still work.
        for (InventoryAction action : List.of(InventoryAction.NOTHING,
                InventoryAction.PICKUP_ALL, InventoryAction.MOVE_TO_OTHER_INVENTORY,
                InventoryAction.PLACE_ALL, InventoryAction.HOTBAR_SWAP)) {
            InventoryClickEvent click = mock(InventoryClickEvent.class);
            when(click.getWhoClicked()).thenReturn(player);
            when(click.getView()).thenReturn(view);
            when(click.getClickedInventory()).thenReturn(top);
            when(click.getCurrentItem()).thenReturn(diamond);
            when(click.getCursor()).thenReturn(diamond);
            when(click.getAction()).thenReturn(action);
            when(click.getHotbarButton()).thenReturn(1);
            when(inventory.getItem(1)).thenReturn(diamond);
            listener.onClick(click);
            verify(click, never()).setCancelled(true);
            assertions++;
        }
        InventoryDragEvent normalDrag = mock(InventoryDragEvent.class);
        when(normalDrag.getWhoClicked()).thenReturn(player);
        when(normalDrag.getOldCursor()).thenReturn(diamond);
        listener.onDrag(normalDrag);
        verify(normalDrag, never()).setCancelled(true);
        assertions++;
        InventoryClickEvent eggTransfer = mock(InventoryClickEvent.class);
        when(eggTransfer.getWhoClicked()).thenReturn(player);
        when(eggTransfer.getView()).thenReturn(view);
        when(eggTransfer.getClickedInventory()).thenReturn(inventory);
        when(eggTransfer.getCurrentItem()).thenReturn(egg);
        when(eggTransfer.getAction()).thenReturn(InventoryAction.MOVE_TO_OTHER_INVENTORY);
        listener.onClick(eggTransfer);
        verify(eggTransfer).setCancelled(true);
        assertions++;
        // An already-cancelled plugin GUI click stays cancelled; no item is recreated.
        check(inventory.getContents()[0] == egg, "ordinary gameplay keeps egg in inventory");

        // Capture the actual dynamically registered executor. The player need not
        // hold the item any more, and even disabled container rules cannot sell eggs.
        Plugin auctions = mock(Plugin.class);
        when(manager.getPlugin("AxAuctions")).thenReturn(auctions);
        when(auctions.isEnabled()).thenReturn(true);
        AxAuctionsHook.register(plugin);
        ArgumentCaptor<EventExecutor> executor = ArgumentCaptor.forClass(EventExecutor.class);
        verify(manager).registerEvent(eq(AxAuctionsPreSellEvent.class), any(Listener.class),
                eq(EventPriority.HIGHEST), executor.capture(), eq(plugin), eq(true));
        ItemStack bundle = item(Material.BUNDLE);
        BundleMeta meta = mock(BundleMeta.class);
        when(bundle.getItemMeta()).thenReturn(meta);
        when(meta.hasItems()).thenReturn(true);
        when(meta.getItems()).thenReturn(List.of(egg));
        for (ItemStack sale : List.of(egg, bundle)) {
            AxAuctionsPreSellEvent event = new AxAuctionsPreSellEvent(sale);
            executor.getValue().execute(null, event);
            check(event.isCancelled(), "egg sale rejected, including bundle");
        }
        AxAuctionsPreSellEvent ordinary = new AxAuctionsPreSellEvent(item(Material.DIAMOND));
        executor.getValue().execute(null, ordinary);
        check(!ordinary.isCancelled(), "ordinary sale allowed");
        System.out.println("PASS: " + assertions + " regression checks");
        messages.close();
    }
}
