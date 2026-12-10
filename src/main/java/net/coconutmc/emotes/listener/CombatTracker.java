package net.coconutmc.emotes.listener;

import net.coconutmc.emotes.CoconutEmotes;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatTracker {
    private final CoconutEmotes plugin;
    private final Map<UUID, Long> last = new ConcurrentHashMap<>();

    public CombatTracker(CoconutEmotes plugin) { this.plugin = plugin; }

    public void hit(Entity damager, Entity victim) {
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        boolean mobs = plugin.settings().combatMobs;
        if (damager instanceof Player a && (victim instanceof Player || (mobs && victim instanceof LivingEntity))) mark(a);
        if (victim instanceof Player b && (damager instanceof Player || (mobs && damager instanceof LivingEntity))) mark(b);
    }

    private void mark(Player p) { last.put(p.getUniqueId(), System.currentTimeMillis()); }

    public boolean inCombat(Player p) {
        Long t = last.get(p.getUniqueId());
        return t != null && System.currentTimeMillis() - t < plugin.settings().combatSeconds * 1000L;
    }

    public void forget(Player p) { last.remove(p.getUniqueId()); }
}
