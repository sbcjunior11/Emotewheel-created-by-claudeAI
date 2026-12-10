package net.coconutmc.emotes;

import net.coconutmc.emotes.data.PlayerData;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.coconutmc.emotes.Messages.ph;

/** Ownership, unlocking, equipping, buying and cooldowns. Main thread only. */
public final class EmoteService {
    public enum Purchase { OK, ALREADY, NOT_PURCHASABLE, OUT_OF_SEASON, NO_ECONOMY, NOT_ENOUGH, LOADING }

    private final CoconutEmotes plugin;

    public EmoteService(CoconutEmotes plugin) { this.plugin = plugin; }

    // ── ownership ─────────────────────────────────────────────
    public boolean owns(Player p, Emote e) {
        if (e.unlock.free) return true;
        if (p.hasPermission("coconutmc.emote.all") || p.hasPermission(e.permissionNode())) return true;
        return plugin.storage().get(p).unlocked.contains(e.id);
    }

    /** Persistently unlocks. Returns true when it was newly unlocked. */
    public boolean unlock(Player p, Emote e, boolean announce) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded || !d.unlocked.add(e.id)) return false;
        d.dirty = true;
        plugin.storage().saveAsync(d);
        if (announce && plugin.settings().announce) {
            plugin.messages().send(p, "unlock.unlocked", ph("emote", e.name));
            p.playSound(Sound.sound(Key.key("minecraft", "entity.player.levelup"), Sound.Source.PLAYER, 0.6f, 1.6f));
        }
        plugin.channel().sync(p);
        return true;
    }

    public boolean lock(Player p, Emote e) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded || !d.unlocked.remove(e.id)) return false;
        for (int i = 0; i < 8; i++) if (e.id.equals(d.equipped[i])) d.equipped[i] = null;
        d.dirty = true;
        plugin.storage().saveAsync(d);
        plugin.channel().sync(p);
        return true;
    }

    // ── equipping ─────────────────────────────────────────────
    /** @param slot 0-7, or -1 for "first free slot (else slot 0)". Returns the slot used, or -1. */
    public int equip(Player p, Emote e, int slot) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded || !owns(p, e)) return -1;
        if (slot < 0) {
            for (int i = 0; i < 8; i++) if (d.equipped[i] == null) { slot = i; break; }
            if (slot < 0) slot = 0;
        }
        for (int i = 0; i < 8; i++) if (e.id.equals(d.equipped[i])) d.equipped[i] = null; // no duplicates
        d.equipped[slot] = e.id;
        d.dirty = true;
        plugin.storage().saveAsync(d);
        plugin.channel().sync(p);
        return slot;
    }

    public void unequip(Player p, int slot) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded || slot < 0 || slot > 7) return;
        d.equipped[slot] = null;
        d.dirty = true;
        plugin.storage().saveAsync(d);
        plugin.channel().sync(p);
    }

    /** Fills the wheel for first-time players. */
    public void applyDefaults(Player p, PlayerData d) {
        if (!d.brandNew) return;
        d.brandNew = false;
        int slot = 0;
        for (String id : plugin.settings().defaultEquipped) {
            Emote e = plugin.registry().get(id);
            if (e != null && slot < 8 && owns(p, e)) d.equipped[slot++] = e.id;
        }
        d.dirty = true;
        plugin.storage().saveAsync(d);
    }

    // ── buying / seasons / achievements ───────────────────────
    public Purchase purchase(Player p, Emote e) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded) return Purchase.LOADING;
        if (owns(p, e)) return Purchase.ALREADY;
        if (e.unlock.price <= 0) return Purchase.NOT_PURCHASABLE;
        if (!e.unlock.inSeason(LocalDate.now())) return Purchase.OUT_OF_SEASON;
        if (!plugin.economy().available()) return Purchase.NO_ECONOMY;
        if (!plugin.economy().has(p, e.unlock.price)) return Purchase.NOT_ENOUGH;
        if (!plugin.economy().withdraw(p, e.unlock.price)) return Purchase.NOT_ENOUGH;
        unlock(p, e, false);
        return Purchase.OK;
    }

    public void checkAdvancements(Player p) {
        LocalDate today = LocalDate.now();
        for (Emote e : plugin.registry().all()) {
            if (e.unlock.advancement.isEmpty() || owns(p, e) || !e.unlock.inSeason(today)) continue;
            NamespacedKey key = NamespacedKey.fromString(e.unlock.advancement);
            if (key == null) continue;
            Advancement adv = Bukkit.getAdvancement(key);
            if (adv != null && p.getAdvancementProgress(adv).isDone()) unlock(p, e, true);
        }
    }

    // ── cooldown ──────────────────────────────────────────────
    public long cooldownLeftMs(Player p) {
        if (p.hasPermission("coconutmc.emote.bypass.cooldown")) return 0;
        return Math.max(0, plugin.storage().get(p).cooldownUntil - System.currentTimeMillis());
    }

    public void startCooldown(Player p, Emote e) {
        plugin.storage().get(p).cooldownUntil =
                System.currentTimeMillis() + (long) (plugin.settings().cooldownFor(e.rarity) * 1000);
    }

    // ── text helpers ──────────────────────────────────────────
    /** One-line "how do I get this" text (MiniMessage). */
    public String unlockHint(Emote e) {
        if (!e.unlock.hint.isEmpty()) return e.unlock.hint;
        List<String> parts = new ArrayList<>();
        if (e.unlock.price > 0) parts.add("Buy for " + plugin.economy().format(e.unlock.price));
        if (!e.unlock.advancement.isEmpty()) parts.add("Achievement reward");
        if (!e.unlock.event.isEmpty()) parts.add("Event: " + e.unlock.event);
        if (!e.unlock.permission.isEmpty()) parts.add("Rank reward");
        if (e.unlock.hasSeason()) parts.add(String.format(Locale.ROOT, "Season %02d/%02d – %02d/%02d",
                e.unlock.from[0], e.unlock.from[1], e.unlock.to[0], e.unlock.to[1]));
        return parts.isEmpty() ? "Staff only" : String.join(" · ", parts);
    }
}
