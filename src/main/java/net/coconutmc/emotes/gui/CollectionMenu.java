package net.coconutmc.emotes.gui;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.EmoteService;
import net.coconutmc.emotes.data.PlayerData;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static net.coconutmc.emotes.Messages.ph;

/** Full emote collection (9x6). Pick a wheel slot along the bottom, then click an emote to equip it there. */
public final class CollectionMenu {
    private static final int[] GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private static final int SLOT_BTN0 = 36, BACK = 44, PREV = 45, INFO = 49, NEXT = 53;

    public static final class Holder implements InventoryHolder {
        Inventory inv;
        int page = 0, target = 0;
        String pendingBuy = null;
        long pendingUntil = 0;
        @Override public @NotNull Inventory getInventory() { return inv; }
    }

    private final CoconutEmotes plugin;

    public CollectionMenu(CoconutEmotes plugin) { this.plugin = plugin; }

    public void open(Player p) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded) { plugin.messages().send(p, "generic.data-loading"); return; }
        Holder h = new Holder();
        for (int i = 0; i < 8; i++) if (d.equipped[i] == null) { h.target = i; break; }
        h.inv = Bukkit.createInventory(h, 54, Glyphs.MENU_TITLE);
        render(p, h);
        p.openInventory(h.inv);
    }

    private int pages() { return Math.max(1, (int) Math.ceil(plugin.registry().size() / (double) GRID.length)); }

    private void render(Player p, Holder h) {
        h.inv.clear();
        PlayerData d = plugin.storage().get(p);
        Icons ic = plugin.icons();
        var msg = plugin.messages();
        List<Emote> all = new ArrayList<>(plugin.registry().all());
        for (int i = 0; i < GRID.length; i++) {
            int n = h.page * GRID.length + i;
            if (n >= all.size()) break;
            Emote e = all.get(n);
            boolean eq = false;
            for (String s : d.equipped) if (e.id.equals(s)) eq = true;
            h.inv.setItem(GRID[i], ic.emote(p, e, Icons.Mode.COLLECTION, eq, false, h.target));
        }
        for (int i = 0; i < 8; i++) {
            Emote e = plugin.registry().get(d.equipped[i]);
            List<Component> lore = new ArrayList<>();
            if (e != null) lore.add(e.name);
            lore.add(msg.get(i == h.target ? "gui.target-lore-selected" : "gui.target-lore"));
            h.inv.setItem(SLOT_BTN0 + i, ic.ui("ui/slot", msg.get("gui.target-name", ph("slot", String.valueOf(i + 1))),
                    lore, i + 1, i == h.target));
        }
        h.inv.setItem(BACK, ic.ui("ui/back", "gui.back", null));
        int pg = pages();
        if (h.page > 0) h.inv.setItem(PREV, ic.ui("ui/prev", "gui.prev", null));
        if (h.page < pg - 1) h.inv.setItem(NEXT, ic.ui("ui/next", "gui.next", null));
        h.inv.setItem(INFO, ic.ui("ui/logo", msg.get("gui.page", ph("page", String.valueOf(h.page + 1)), ph("pages", String.valueOf(pg))),
                null, 1, false));
    }

    public void click(Player p, Holder h, InventoryClickEvent ev) {
        int raw = ev.getRawSlot();
        if (raw < 0 || raw >= 54) return;
        ClickType ct = ev.getClick();

        if (raw == BACK) { later(() -> plugin.wheel().open(p)); return; }
        if (raw == PREV && h.page > 0) { h.page--; render(p, h); return; }
        if (raw == NEXT && h.page < pages() - 1) { h.page++; render(p, h); return; }

        if (raw >= SLOT_BTN0 && raw < SLOT_BTN0 + 8) {
            int slot = raw - SLOT_BTN0;
            if (ct == ClickType.SHIFT_RIGHT) {
                plugin.service().unequip(p, slot);
                plugin.messages().send(p, "equip.unequipped", ph("slot", String.valueOf(slot + 1)));
            } else {
                h.target = slot;
            }
            render(p, h);
            return;
        }

        int gi = -1;
        for (int i = 0; i < GRID.length; i++) if (GRID[i] == raw) gi = i;
        if (gi < 0) return;
        List<Emote> all = new ArrayList<>(plugin.registry().all());
        int n = h.page * GRID.length + gi;
        if (n >= all.size()) return;
        Emote e = all.get(n);

        if (ct == ClickType.RIGHT || ct == ClickType.SHIFT_RIGHT) {
            later(() -> { p.closeInventory(); plugin.manager().play(p, e, true); });
            return;
        }
        if (ct != ClickType.LEFT && ct != ClickType.SHIFT_LEFT) return;

        var msg = plugin.messages();
        if (plugin.service().owns(p, e)) {
            int slot = plugin.service().equip(p, e, h.target);
            if (slot >= 0) msg.send(p, "equip.equipped", ph("emote", e.name), ph("slot", String.valueOf(slot + 1)));
            render(p, h);
            return;
        }
        // locked: purchase flow (two clicks)
        String price = plugin.economy().format(e.unlock.price);
        if (e.unlock.price > 0 && e.id.equals(h.pendingBuy) && System.currentTimeMillis() < h.pendingUntil) {
            h.pendingBuy = null;
            EmoteService.Purchase r = plugin.service().purchase(p, e);
            switch (r) {
                case OK -> msg.send(p, "unlock.purchased", ph("emote", e.name), ph("price", price));
                case NOT_ENOUGH -> msg.send(p, "unlock.not-enough", ph("emote", e.name), ph("price", price));
                case NO_ECONOMY -> msg.send(p, "unlock.no-economy");
                case OUT_OF_SEASON -> msg.send(p, "unlock.out-of-season", ph("emote", e.name), ph("hint", plugin.service().unlockHint(e)));
                case LOADING -> msg.send(p, "generic.data-loading");
                default -> msg.send(p, "unlock.not-purchasable", ph("emote", e.name), ph("hint", plugin.service().unlockHint(e)));
            }
            render(p, h);
        } else if (e.unlock.price > 0 && plugin.economy().available() && e.unlock.inSeason(java.time.LocalDate.now())) {
            h.pendingBuy = e.id;
            h.pendingUntil = System.currentTimeMillis() + 8000;
            msg.send(p, "unlock.purchase-confirm", ph("emote", e.name), ph("price", price));
        } else if (e.unlock.price > 0 && !e.unlock.inSeason(java.time.LocalDate.now())) {
            msg.send(p, "unlock.out-of-season", ph("emote", e.name), ph("hint", plugin.service().unlockHint(e)));
        } else {
            msg.send(p, "unlock.not-purchasable", ph("emote", e.name), ph("hint", plugin.service().unlockHint(e)));
        }
    }

    private void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }
}
