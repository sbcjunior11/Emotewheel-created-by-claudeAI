package net.coconutmc.emotes.data;

import net.coconutmc.emotes.CoconutEmotes;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * SQLite persistence. One connection, one IO thread, so the main thread never touches the database.
 * Player data is cached while the player is online.
 */
public final class Storage {
    private final CoconutEmotes plugin;
    private Connection conn;
    private ExecutorService io;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public Storage(CoconutEmotes plugin) { this.plugin = plugin; }

    public void init() throws Exception {
        File f = new File(plugin.getDataFolder(), plugin.settings().dbFile);
        plugin.getDataFolder().mkdirs();
        Class.forName("org.sqlite.JDBC"); // bundled with Paper
        conn = DriverManager.getConnection("jdbc:sqlite:" + f.getAbsolutePath());
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("CREATE TABLE IF NOT EXISTS player_settings (" +
                    "uuid TEXT PRIMARY KEY, effects INTEGER NOT NULL DEFAULT 1, " +
                    "sounds INTEGER NOT NULL DEFAULT 1, equipped TEXT NOT NULL DEFAULT '')");
            st.execute("CREATE TABLE IF NOT EXISTS player_unlocks (" +
                    "uuid TEXT NOT NULL, emote TEXT NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY (uuid, emote))");
        }
        io = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "CoconutEmotes-IO");
            t.setDaemon(true);
            return t;
        });
    }

    /** Cached data, or a throw-away placeholder (loaded=false) while the async load is still running. */
    public PlayerData get(UUID id) {
        PlayerData d = cache.get(id);
        if (d != null) return d;
        PlayerData ph = new PlayerData(id);
        ph.loaded = false;
        return ph;
    }

    public PlayerData get(Player p) { return get(p.getUniqueId()); }

    public void loadAsync(Player p, Consumer<PlayerData> done) {
        UUID id = p.getUniqueId();
        CompletableFuture.supplyAsync(() -> {
            try { return loadNow(id); } catch (SQLException e) { throw new CompletionException(e); }
        }, io).whenComplete((data, ex) -> {
            PlayerData result = data;
            if (ex != null || result == null) {
                plugin.getLogger().log(Level.SEVERE, "Could not load emote data for " + p.getName(), ex);
                result = new PlayerData(id);
                result.loaded = false; // never overwrite the real row
            }
            final PlayerData fin = result;
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline()) return;
                cache.put(id, fin);
                done.accept(fin);
            });
        });
    }

    private PlayerData loadNow(UUID id) throws SQLException {
        PlayerData d = new PlayerData(id);
        try (PreparedStatement ps = conn.prepareStatement("SELECT effects, sounds, equipped FROM player_settings WHERE uuid=?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    d.effects = rs.getInt(1) != 0;
                    d.sounds = rs.getInt(2) != 0;
                    String[] parts = rs.getString(3).split(",", -1);
                    for (int i = 0; i < 8 && i < parts.length; i++) d.equipped[i] = parts[i].isEmpty() ? null : parts[i];
                } else {
                    d.brandNew = true;
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT emote FROM player_unlocks WHERE uuid=?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) d.unlocked.add(rs.getString(1));
            }
        }
        return d;
    }

    /** Marks dirty and queues a save with a snapshot taken on the calling (main) thread. */
    public void saveAsync(PlayerData d) {
        if (!d.loaded || io == null || io.isShutdown()) return;
        d.dirty = false;
        final String id = d.id.toString();
        final boolean fx = d.effects, snd = d.sounds;
        final String eq = serialize(d.equipped);
        final List<String> unlocks = new ArrayList<>(d.unlocked);
        io.execute(() -> {
            try {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO player_settings(uuid,effects,sounds,equipped) VALUES(?,?,?,?) " +
                        "ON CONFLICT(uuid) DO UPDATE SET effects=excluded.effects, sounds=excluded.sounds, equipped=excluded.equipped")) {
                    ps.setString(1, id); ps.setInt(2, fx ? 1 : 0); ps.setInt(3, snd ? 1 : 0); ps.setString(4, eq);
                    ps.executeUpdate();
                }
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM player_unlocks WHERE uuid=?")) {
                    del.setString(1, id); del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement("INSERT INTO player_unlocks(uuid,emote,ts) VALUES(?,?,?)")) {
                    long now = System.currentTimeMillis();
                    for (String e : unlocks) { ins.setString(1, id); ins.setString(2, e); ins.setLong(3, now); ins.addBatch(); }
                    ins.executeBatch();
                }
                conn.commit();
            } catch (SQLException ex) {
                try { conn.rollback(); } catch (SQLException ignored) { }
                plugin.getLogger().log(Level.SEVERE, "Could not save emote data for " + id, ex);
            } finally {
                try { conn.setAutoCommit(true); } catch (SQLException ignored) { }
            }
        });
    }

    private static String serialize(String[] eq) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eq.length; i++) { if (i > 0) sb.append(','); if (eq[i] != null) sb.append(eq[i]); }
        return sb.toString();
    }

    public void flushDirty() {
        for (PlayerData d : cache.values()) if (d.dirty) saveAsync(d);
    }

    public void unload(Player p) {
        PlayerData d = cache.remove(p.getUniqueId());
        if (d != null && d.dirty) saveAsync(d);
    }

    public void close() {
        if (io == null) return;
        for (PlayerData d : cache.values()) if (d.dirty) saveAsync(d);
        io.shutdown();
        try { io.awaitTermination(10, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        try { if (conn != null) conn.close(); } catch (SQLException ignored) { }
        cache.clear();
    }
}
