package net.coconutmc.emotes.anim;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.data.PlayerData;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Runtime state of one playing emote + the toolbox scripts use.
 * Everything here runs on the main thread. All particles go through {@link #take(int)}
 * so a single emote can never exceed the configured particle budget.
 */
public final class EmoteSession {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static final class Floater {
        final Entity entity; final int dieAt; final Vector vel;
        Floater(Entity e, int dieAt, Vector vel) { this.entity = e; this.dieAt = dieAt; this.vel = vel; }
    }

    private final CoconutEmotes plugin;
    private final EmoteManager mgr;

    public final Player p;
    public final Emote emote;
    public final boolean preview;
    public final int dur;
    public int t = 0;
    public final float baseYaw, basePitch;
    public final Location origin;
    public final boolean moves;
    public final Map<String, Object> state = new HashMap<>();

    boolean selfTp;
    int used;
    private final List<Entity> entities = new ArrayList<>();
    private final List<Floater> floaters = new ArrayList<>();
    private final List<Player> viewers = new ArrayList<>();
    private final List<Player> hidden = new ArrayList<>();

    EmoteSession(CoconutEmotes plugin, EmoteManager mgr, Player p, Emote emote, boolean preview) {
        this.plugin = plugin; this.mgr = mgr; this.p = p; this.emote = emote; this.preview = preview;
        int d = emote.duration;
        if (preview) d = Math.min(d, plugin.settings().previewSeconds * 20);
        this.dur = d;
        this.origin = p.getLocation().clone();
        this.baseYaw = origin.getYaw();
        this.basePitch = origin.getPitch();
        this.moves = Scripts.movesPlayer(emote.id);
        refreshViewers();
    }

    // ── lifecycle (called by the manager) ─────────────────────
    void tickOnce() {
        used = 0;
        if (t % 10 == 0) refreshViewers();
        if (t == 0 && !emote.startSound.isEmpty()) rawSound(emote.startSound, 1f, 1f);
        Scripts.of(emote.id).tick(this);
        tickFloaters();
        if (t == dur - 1 && !emote.endSound.isEmpty()) rawSound(emote.endSound, 1f, 1f);
        t++;
    }

    boolean finished() { return t >= dur; }

    void dispose() {
        for (Entity e : entities) if (e.isValid()) e.remove();
        entities.clear();
        floaters.clear();
        state.clear();
    }

    private void refreshViewers() {
        viewers.clear(); hidden.clear();
        double range = plugin.settings().viewDistance;
        for (Player v : p.getWorld().getNearbyPlayers(p.getLocation(), range)) {
            if (v.equals(p)) { viewers.add(v); continue; }
            if (preview || !v.canSee(p)) { hidden.add(v); continue; }
            PlayerData d = plugin.storage().get(v);
            if (d.effects) viewers.add(v); else hidden.add(v);
        }
        if (!hidden.isEmpty() && !entities.isEmpty()) {
            for (Player v : hidden) for (Entity e : entities) v.hideEntity(plugin, e);
        }
    }

    // ── geometry ──────────────────────────────────────────────
    /** Point relative to the player: right / up / forward, using the yaw the emote started with. */
    public Location rel(double right, double up, double fwd) {
        double yaw = Math.toRadians(baseYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        Location l = p.getLocation();
        return l.add(rx * right + fx * fwd, up, rz * right + fz * fwd);
    }

    // ── player body ───────────────────────────────────────────
    public void swing(boolean mainHand) {
        if (mainHand) p.swingMainHand(); else p.swingOffHand();
    }

    /** Turns the player's camera/body (teleport in place). No-op if rotate-player is disabled. */
    public void look(float yaw, float pitch) {
        if (!plugin.settings().rotate) return;
        Location l = p.getLocation();
        l.setYaw(yaw); l.setPitch(pitch);
        selfTp = true;
        try { p.teleport(l, PlayerTeleportEvent.TeleportCause.PLUGIN); } finally { selfTp = false; }
    }

    @SuppressWarnings("deprecation")
    public void hop(double vy) {
        if (!p.isOnGround()) return;
        Vector v = p.getVelocity();
        p.setVelocity(new Vector(v.getX(), vy, v.getZ()));
    }

    // ── particles (budgeted) ──────────────────────────────────
    private int take(int want) {
        double x = want * emote.density * plugin.settings().density;
        int n = (int) x;
        if (ThreadLocalRandom.current().nextDouble() < x - n) n++;
        if (n <= 0) return 0;
        if (used + n > plugin.settings().perEmoteCap || mgr.globalUsed + n > plugin.settings().globalCap) return 0;
        used += n; mgr.globalUsed += n;
        return n;
    }

    public void particle(Particle type, Location l, int count, double dx, double dy, double dz, double speed) {
        int n = take(count);
        if (n == 0) return;
        for (Player v : viewers) v.spawnParticle(type, l, n, dx, dy, dz, speed);
    }

    public <T> void particle(Particle type, Location l, int count, double dx, double dy, double dz, double speed, T data) {
        int n = take(count);
        if (n == 0) return;
        for (Player v : viewers) v.spawnParticle(type, l, n, dx, dy, dz, speed, data);
    }

    public static Particle.DustOptions dustOpt(int rgb, float size) {
        return new Particle.DustOptions(Color.fromRGB(rgb), size);
    }

    public void dust(Location l, int rgb, float size, int count, double spread) {
        particle(Particle.DUST, l, count, spread, spread, spread, 0, dustOpt(rgb, size));
    }

    /** Horizontal ring of dust around the player (or any centre). */
    public void ring(Location c, int rgb, float size, double r, int pts, double phase, double y) {
        int n = take(pts);
        if (n == 0) return;
        Particle.DustOptions o = dustOpt(rgb, size);
        for (int i = 0; i < n; i++) {
            double a = phase + i * (Math.PI * 2 / n);
            Location l = c.clone().add(Math.cos(a) * r, y, Math.sin(a) * r);
            for (Player v : viewers) v.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, o);
        }
    }

    // ── sound ─────────────────────────────────────────────────
    public void sound(String key, float vol, float pitch) {
        if (emote.sound) rawSound(key, vol, pitch);
    }

    private void rawSound(String key, float vol, float pitch) {
        if (!plugin.settings().sounds) return;
        Location l = p.getLocation();
        float volume = vol * plugin.settings().volume;
        for (Player v : viewers) {
            if (plugin.storage().get(v).sounds) v.playSound(l, key, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    // ── display entities (holograms) ──────────────────────────
    private void track(Display d) {
        entities.add(d);
        if (preview) p.showEntity(plugin, d);
        for (Player v : hidden) v.hideEntity(plugin, d);
    }

    private static Transformation scaled(float scale) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf());
    }

    public ItemStack model(String path) {
        ItemStack it = new ItemStack(Material.COCOA_BEANS);
        it.editMeta(m -> m.setItemModel(new NamespacedKey("coconutmc", path)));
        return it;
    }

    public ItemDisplay item(Location l, ItemStack stack, float scale) {
        ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, e -> {
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTransformation(scaled(scale));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(2);
            e.setViewRange(0.6f);
            e.setPersistent(false);
            if (preview) e.setVisibleByDefault(false);
        });
        track(d);
        return d;
    }

    public ItemDisplay item(Location l, ItemStack stack, Transformation tr) {
        ItemDisplay d = item(l, stack, 1f);
        d.setTransformation(tr);
        return d;
    }

    public TextDisplay text(Location l, String mini, float scale) {
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, e -> {
            e.text(MM.deserialize(mini));
            e.setBillboard(Display.Billboard.CENTER);
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(true);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformation(scaled(scale));
            e.setTeleportDuration(2);
            e.setViewRange(0.6f);
            e.setPersistent(false);
            if (preview) e.setVisibleByDefault(false);
        });
        track(d);
        return d;
    }

    /** Rising text bubble above the head that removes itself. */
    public void pop(String mini, float scale, int life, double rise) {
        if (floaters.size() >= 4) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = rel(r.nextDouble(-0.5, 0.5), 2.5, 0);
        TextDisplay d = text(l, mini, scale);
        floaters.add(new Floater(d, t + life, new Vector(0, rise, 0)));
    }

    private void tickFloaters() {
        for (Iterator<Floater> it = floaters.iterator(); it.hasNext(); ) {
            Floater f = it.next();
            if (t >= f.dieAt || !f.entity.isValid()) {
                f.entity.remove();
                entities.remove(f.entity);
                it.remove();
            } else {
                f.entity.teleport(f.entity.getLocation().add(f.vel));
            }
        }
    }

    public void teleport(Entity e, Location l) { e.teleport(l); }
}
