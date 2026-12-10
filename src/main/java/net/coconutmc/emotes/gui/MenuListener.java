package net.coconutmc.emotes.gui;

import net.coconutmc.emotes.CoconutEmotes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;

/** Menus are pure UI: every interaction is cancelled and routed to the menu classes. */
public final class MenuListener implements Listener {
    private final CoconutEmotes plugin;

    public MenuListener(CoconutEmotes plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        var holder = e.getInventory().getHolder();
        if (!(holder instanceof WheelMenu.Holder) && !(holder instanceof CollectionMenu.Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getInventory()) return;
        if (holder instanceof WheelMenu.Holder h) plugin.wheel().click(p, h, e);
        else if (holder instanceof CollectionMenu.Holder h) plugin.collection().click(p, h, e);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        var holder = e.getInventory().getHolder();
        if (holder instanceof WheelMenu.Holder || holder instanceof CollectionMenu.Holder) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMove(InventoryMoveItemEvent e) {
        var a = e.getDestination().getHolder();
        if (a instanceof WheelMenu.Holder || a instanceof CollectionMenu.Holder) e.setCancelled(true);
    }
}
