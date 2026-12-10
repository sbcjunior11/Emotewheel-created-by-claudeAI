package net.coconutmc.emotes.anim;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.Settings;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.logging.Level;

import static net.coconutmc.emotes.Messages.ph;

/**
 * Owns every running emote. A SINGLE repeating task drives all sessions and is cancelled
 * automatically when the last emote ends, so an idle server runs zero emote tasks.
 */
public final class EmoteManager {
    private final CoconutEmotes plugin;
    private final Map<UUID, EmoteSession> sessions = new HashMap<>();
    private BukkitTask ticker;
    int globalUsed;

    public EmoteManager(CoconutEmotes plugin) { this.plugin = plugin; }

    public boolean isEmoting(Player p) { return sessions.containsKey(p.getUniqueId()); }

    public EmoteSession session(Player p) { return sessions.get(p.getUniqueId()); }

    /** True while the plugin itself is teleporting this player to rotate them. */
    public boolean isSelfTeleport(Player p) {
        EmoteSession s = sessions.get(p.getUniqueId());
        return s != null && s.selfTp;
    }

    /**
     * Validates and starts an emote; tells the player why if it can't start.
     * @param preview effects only visible to the player, ignores ownership/cooldown, length-capped
     */
    public boolean play(Player p, Emote e, boolean preview) {
        Settings st = plugin.settings();
        var msg = plugin.messages();
        if (!p.hasPermission("coconutmc.emote.use")) { msg.send(p, "generic.no-permission"); return false; }
        if (plugin.storage().get(p).loaded == false) { msg.send(p, "generic.data-loading"); return false; }
        if (!preview && !plugin.service().owns(p, e)) {
            msg.send(p, "play.locked", ph("emote", e.name), ph("hint", plugin.service().unlockHint(e)));
            return false;
        }
        if (st.disabledWorlds.contains(p.getWorld().getName().toLowerCase(Locale.ROOT))
                && !p.hasPermission("coconutmc.emote.bypass.world")) { msg.send(p, "play.world"); return false; }
        if (st.disableInCombat && plugin.combat().inCombat(p) && !p.hasPermission("coconutmc.emote.bypass.combat")) {
            msg.send(p, "play.combat"); return false;
        }
        if (p.isDead() || p.isSleeping() || p.isInsideVehicle() || p.isGliding() || p.isSwimming() || p.isFlying()
                || p.isInWater()) { msg.send(p, "play.state"); return false; }
        if (st.requireGround && !onGround(p)) { msg.send(p, "play.ground"); return false; }
        if (!preview) {
            long left = plugin.service().cooldownLeftMs(p);
            if (left > 0 && !isEmoting(p)) {
                msg.send(p, "play.cooldown", ph("seconds", String.valueOf((int) Math.ceil(left / 1000.0))));
                return false;
            }
        }

        stop(p, false);
        EmoteSession s = new EmoteSession(plugin, this, p, e, preview);
        sessions.put(p.getUniqueId(), s);
        if (!preview) plugin.service().startCooldown(p, e);
        p.sendActionBar(msg.get("play.actionbar", ph("emote", e.name)));
        if (preview) msg.send(p, "play.preview", ph("emote", e.name));
        ensureTicker();
        return true;
    }

    @SuppressWarnings("deprecation")
    private static boolean onGround(Player p) { return p.isOnGround(); }

    /** Stops the player's emote (if any) and removes its entities. */
    public void stop(Player p, boolean notify) {
        EmoteSession s = sessions.remove(p.getUniqueId());
        if (s == null) return;
        s.dispose();
        if (notify && p.isOnline()) {
            p.sendActionBar(Component.empty());
            plugin.messages().send(p, "play.stopped");
        }
    }

    public void stopAll() {
        for (EmoteSession s : sessions.values()) s.dispose();
        sessions.clear();
        if (ticker != null) { ticker.cancel(); ticker = null; }
    }

    private void ensureTicker() {
        if (ticker == null) ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        globalUsed = 0;
        Settings st = plugin.settings();
        Iterator<Map.Entry<UUID, EmoteSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            EmoteSession s = it.next().getValue();
            boolean end;
            try {
                end = invalid(s, st);
                if (!end) { s.tickOnce(); end = s.finished(); }
            } catch (Throwable ex) {
                plugin.getLogger().log(Level.WARNING, "Emote '" + s.emote.id + "' failed and was stopped", ex);
                end = true;
            }
            if (end) { s.dispose(); it.remove(); }
        }
        if (sessions.isEmpty() && ticker != null) { ticker.cancel(); ticker = null; }
    }

    private boolean invalid(EmoteSession s, Settings st) {
        Player p = s.p;
        if (!p.isOnline() || p.isDead() || p.isInsideVehicle() || p.isGliding() || p.isSleeping()) return true;
        Location now = p.getLocation(), o = s.origin;
        if (now.getWorld() != o.getWorld()) return true;
        if (st.cancelMove && !s.moves) {
            double dx = now.getX() - o.getX(), dz = now.getZ() - o.getZ();
            if (dx * dx + dz * dz > st.moveThreshold * st.moveThreshold || Math.abs(now.getY() - o.getY()) > 1.0) return true;
        }
        return false;
    }
}
