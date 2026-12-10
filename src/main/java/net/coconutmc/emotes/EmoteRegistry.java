package net.coconutmc.emotes;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

public final class EmoteRegistry {
    private final CoconutEmotes plugin;
    private volatile Map<String, Emote> emotes = new LinkedHashMap<>();

    public EmoteRegistry(CoconutEmotes plugin) { this.plugin = plugin; }

    public void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "emotes.yml"));
        ConfigurationSection root = y.getConfigurationSection("emotes");
        Map<String, Emote> map = new LinkedHashMap<>();
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(id);
                if (s == null) continue;
                try {
                    map.put(id, parse(id, s));
                } catch (Exception ex) {
                    plugin.getLogger().warning("Skipping emote '" + id + "': " + ex.getMessage());
                }
            }
        }
        emotes = map;
        plugin.getLogger().info("Loaded " + map.size() + " emotes.");
    }

    private Emote parse(String id, ConfigurationSection s) {
        ConfigurationSection u = s.getConfigurationSection("unlock");
        boolean free = u == null || u.getBoolean("free", false);
        int[] from = null, to = null;
        if (u != null && u.isConfigurationSection("season")) {
            from = md(u.getString("season.from"));
            to = md(u.getString("season.to"));
        }
        Emote.Unlock unlock = new Emote.Unlock(
                free,
                u == null ? "" : u.getString("permission", ""),
                u == null ? 0 : u.getDouble("price", 0),
                u == null ? "" : u.getString("advancement", ""),
                u == null ? "" : u.getString("event", ""),
                from, to,
                u == null ? "" : u.getString("hint", ""));
        return new Emote(
                id,
                s.getString("name", id),
                s.getStringList("description"),
                Rarity.parse(s.getString("rarity")),
                Math.max(20, s.getInt("duration", 100)),
                s.getBoolean("sound", true),
                Math.max(0.0, s.getDouble("particles", 1.0)),
                s.getString("start-sound", ""),
                s.getString("end-sound", ""),
                unlock);
    }

    private static int[] md(String s) {
        if (s == null) return null;
        String[] p = s.split("-");
        if (p.length != 2) throw new IllegalArgumentException("season dates must look like MM-DD, got '" + s + "'");
        return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())};
    }

    public Emote get(String id) { return id == null ? null : emotes.get(id.toLowerCase(Locale.ROOT)); }
    public Collection<Emote> all() { return emotes.values(); }
    public List<String> ids() { return new ArrayList<>(emotes.keySet()); }
    public int size() { return emotes.size(); }
}
