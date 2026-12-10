package net.coconutmc.emotes.gui;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import static net.coconutmc.emotes.Messages.ph;

/**
 * The vanilla-compatible emote wheel: a 9x5 chest whose background is drawn by the resource pack.
 * The eight emote slots sit on a ring around the CoconutMC logo.
 */
public final class WheelMenu {
    /** N, NE, E, SE, S, SW, W, NW – inventory slot indexes. */
    public static final int[] SLOTS = {4, 15, 25, 33, 40, 29, 19, 11};
    public static final int CENTER = 22, BTN_FX = 0, BTN_SND = 8, BTN_COLLECTION = 36, BTN_STOP = 44;

    public static final class Holder implements InventoryHolder {
        Inventory inv;
        int selected = -1;
        @Override public @NotNull Inventory getInventory() { return inv; }
    }

    private final CoconutEmotes plugin;

    public WheelMenu(CoconutEmotes plugin) { this.plugin = plugin; }

    public void open(Player p) {
        if (!plugin.storage().get(p).loaded) { plugin.messages().send(p, "generic.data-loading"); return; }
        Holder h = new Holder();
        h.inv = Bukkit.createInventory(h, 45, Glyphs.WHEEL_TITLE);
        render(p, h);
        p.openInventory(h.inv);
    }

    private void render(Player p, Holder h) {
        PlayerData d = plugin.storage().get(p);
        Icons ic = plugin.icons();
        var msg = plugin.messages();
        for (int i = 0; i < 8; i++) {
            Emote e = plugin.registry().get(d.equipped[i]);
            h.inv.setItem(SLOTS[i], e == null ? ic.emptySlot(i)
                    : ic.emote(p, e, Icons.Mode.WHEEL, true, i == h.selected, i));
        }
        Emote sel = h.selected >= 0 ? plugin.registry().get(d.equipped[h.selected]) : null;
        h.inv.setItem(CENTER, sel == null ? ic.logo() : ic.emote(p, sel, Icons.Mode.WHEEL, true, true, h.selected));
        h.inv.setItem(BTN_COLLECTION, ic.ui("ui/collection", "gui.open-collection", "gui.open-collection-lore"));
        h.inv.setItem(BTN_STOP, ic.ui("ui/stop", "gui.stop-name", "gui.stop-lore"));
        h.inv.setItem(BTN_FX, ic.ui(d.effects ? "ui/fx_on" : "ui/fx_off", d.effects ? "gui.fx-name-on" : "gui.fx-name-off", "gui.fx-lore"));
        h.inv.setItem(BTN_SND, ic.ui(d.sounds ? "ui/sound_on" : "ui/sound_off", d.sounds ? "gui.snd-name-on" : "gui.snd-name-off", "gui.snd-lore"));
    }

    public void click(Player p, Holder h, InventoryClickEvent ev) {
        int raw = ev.getRawSlot();
        if (raw < 0 || raw >= 45) return;
        ClickType ct = ev.getClick();
        PlayerData d = plugin.storage().get(p);

        if (raw == BTN_COLLECTION) { later(() -> plugin.collection().open(p)); return; }
        if (raw == BTN_STOP) { later(() -> { p.closeInventory(); plugin.manager().stop(p, true); }); return; }
        if (raw == BTN_FX) { d.effects = !d.effects; d.dirty = true; plugin.storage().saveAsync(d);
            plugin.messages().send(p, d.effects ? "settings.effects-on" : "settings.effects-off"); render(p, h); return; }
        if (raw == BTN_SND) { d.sounds = !d.sounds; d.dirty = true; plugin.storage().saveAsync(d);
            plugin.messages().send(p, d.sounds ? "settings.sounds-on" : "settings.sounds-off"); render(p, h); return; }

        int idx = -1;
        for (int i = 0; i < 8; i++) if (SLOTS[i] == raw) idx = i;
        if (idx < 0) return;
        Emote e = plugin.registry().get(d.equipped[idx]);
        if (e == null) { later(() -> plugin.collection().open(p)); return; }

        final int slot = idx;
        switch (ct) {
            case LEFT -> later(() -> { p.closeInventory(); plugin.manager().play(p, e, false); });
            case SHIFT_LEFT -> later(() -> { p.closeInventory(); plugin.manager().play(p, e, true); });
            case RIGHT -> { h.selected = slot; render(p, h); }
            case SHIFT_RIGHT -> {
                plugin.service().unequip(p, slot);
                plugin.messages().send(p, "equip.unequipped", ph("slot", String.valueOf(slot + 1)));
                if (h.selected == slot) h.selected = -1;
                render(p, h);
            }
            default -> { }
        }
    }

    private void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }
}
