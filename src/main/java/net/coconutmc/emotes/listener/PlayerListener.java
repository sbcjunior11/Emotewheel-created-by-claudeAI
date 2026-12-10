package net.coconutmc.emotes.listener;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Settings;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

public final class PlayerListener implements Listener {
    private final CoconutEmotes plugin;

    public PlayerListener(CoconutEmotes plugin) { this.plugin = plugin; }

    // ── join / quit ───────────────────────────────────────────
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.storage().loadAsync(p, d -> {
            plugin.service().applyDefaults(p, d);
            plugin.service().checkAdvancements(p);
            plugin.channel().sync(p);
        });
        Settings st = plugin.settings();
        if (st.packSend && !st.packUrl.isEmpty()) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) p.setResourcePack(st.packUrl, st.packSha1, st.packRequired,
                        MiniMessage.miniMessage().deserialize(st.packPrompt));
            }, 20L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        plugin.manager().stop(p, false);
        plugin.storage().unload(p);
        plugin.combat().forget(p);
        plugin.channel().forget(p);
    }

    @EventHandler
    public void onChannel(PlayerRegisterChannelEvent e) {
        if (e.getChannel().equals(net.coconutmc.emotes.net.ClientChannel.CHANNEL)) plugin.channel().markPresent(e.getPlayer());
    }

    @EventHandler
    public void onAdvancement(PlayerAdvancementDoneEvent e) {
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.service().checkAdvancements(e.getPlayer()));
    }

    // ── triggers ──────────────────────────────────────────────
    /** Sneak + Swap-Hands (F) opens the wheel – the closest vanilla gets to a hotkey. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!plugin.settings().swapTrigger || !p.isSneaking() || !p.hasPermission("coconutmc.emote.use")) return;
        e.setCancelled(true);
        plugin.openWheel(p);
    }

    // ── cancellation ──────────────────────────────────────────
    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && plugin.settings().cancelSneak && plugin.manager().isEmoting(e.getPlayer()))
            plugin.manager().stop(e.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && plugin.settings().cancelDamage && plugin.manager().isEmoting(p))
            plugin.manager().stop(p, true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        plugin.combat().hit(e.getDamager(), e.getEntity());
        if (e.getDamager() instanceof Player p && plugin.manager().isEmoting(p)) plugin.manager().stop(p, true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL || !plugin.settings().cancelInteract) return;
        if (plugin.manager().isEmoting(e.getPlayer())) plugin.manager().stop(e.getPlayer(), true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (!plugin.manager().isEmoting(p) || plugin.manager().isSelfTeleport(p)) return;
        if (plugin.settings().cancelTeleport) plugin.manager().stop(p, true);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) { plugin.manager().stop(e.getPlayer(), false); }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) { plugin.manager().stop(e.getEntity(), false); }
}
