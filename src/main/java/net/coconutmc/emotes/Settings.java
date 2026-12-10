package net.coconutmc.emotes;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.*;

/** Snapshot of config.yml. A new instance is created on every reload. */
public final class Settings {
    public final String dbFile;
    public final int autosaveMinutes;
    public final boolean swapTrigger;
    public final double cooldown;
    public final Map<Rarity, Double> rarityCooldown = new EnumMap<>(Rarity.class);
    public final boolean requireGround, rotate, cancelMove, cancelSneak, cancelDamage, cancelInteract, cancelTeleport;
    public final double moveThreshold;
    public final int previewSeconds;
    public final Set<String> disabledWorlds = new HashSet<>();
    public final boolean disableInCombat, combatMobs;
    public final int combatSeconds;
    public final double density, viewDistance;
    public final int perEmoteCap, globalCap;
    public final boolean sounds;
    public final float volume;
    public final boolean packSend, packRequired;
    public final String packUrl, packSha1, packPrompt;
    public final boolean companion;
    public final String companionKey;
    public final boolean announce, useVault;
    public final List<String> defaultEquipped;

    public Settings(FileConfiguration c) {
        dbFile = c.getString("storage.file", "data.db");
        autosaveMinutes = Math.max(1, c.getInt("storage.autosave-minutes", 5));
        swapTrigger = c.getBoolean("triggers.swap-hand-sneak", true);
        cooldown = c.getDouble("emotes.cooldown-seconds", 3);
        for (Rarity r : Rarity.values()) {
            String path = "emotes.rarity-cooldowns." + r.key();
            if (c.contains(path)) rarityCooldown.put(r, c.getDouble(path));
        }
        requireGround = c.getBoolean("emotes.require-on-ground", true);
        rotate = c.getBoolean("emotes.rotate-player", true);
        cancelMove = c.getBoolean("emotes.cancel-on.move", true);
        cancelSneak = c.getBoolean("emotes.cancel-on.sneak", true);
        cancelDamage = c.getBoolean("emotes.cancel-on.damage", true);
        cancelInteract = c.getBoolean("emotes.cancel-on.interact", true);
        cancelTeleport = c.getBoolean("emotes.cancel-on.teleport", true);
        moveThreshold = Math.max(0.1, c.getDouble("emotes.move-threshold", 0.6));
        previewSeconds = Math.max(1, c.getInt("emotes.preview-seconds", 6));
        for (String w : c.getStringList("emotes.disabled-worlds")) disabledWorlds.add(w.toLowerCase(Locale.ROOT));
        disableInCombat = c.getBoolean("emotes.disable-in-combat", true);
        combatSeconds = Math.max(1, c.getInt("emotes.combat-seconds", 10));
        combatMobs = c.getBoolean("emotes.combat-include-mobs", true);
        density = Math.max(0, Math.min(2.0, c.getDouble("visuals.particle-density", 1.0)));
        viewDistance = Math.max(8, c.getDouble("visuals.view-distance", 32));
        perEmoteCap = Math.max(10, c.getInt("visuals.max-particles-per-tick-per-emote", 80));
        globalCap = Math.max(50, c.getInt("visuals.max-particles-per-tick-global", 600));
        sounds = c.getBoolean("visuals.sounds-enabled", true);
        volume = (float) Math.max(0, c.getDouble("visuals.sound-volume", 1.0));
        packSend = c.getBoolean("resource-pack.send-on-join", false);
        packRequired = c.getBoolean("resource-pack.required", false);
        packUrl = c.getString("resource-pack.url", "");
        packSha1 = c.getString("resource-pack.sha1", "");
        packPrompt = c.getString("resource-pack.prompt", "");
        companion = c.getBoolean("companion.enabled", true);
        companionKey = c.getString("companion.suggested-key", "G");
        announce = c.getBoolean("unlocks.announce", true);
        useVault = c.getBoolean("unlocks.use-vault", true);
        defaultEquipped = c.getStringList("defaults.equipped");
    }

    public double cooldownFor(Rarity r) { return rarityCooldown.getOrDefault(r, cooldown); }
}
