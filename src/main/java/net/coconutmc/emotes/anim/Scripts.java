package net.coconutmc.emotes.anim;

import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Procedural animations for the 16 CoconutMC emotes.
 *
 * Vanilla servers cannot play keyframed body animations on real players, so each emote combines
 * what the server CAN do: arm swings, hops, camera/body rotation, movement, particles, sounds and
 * Display-entity holograms (items / text), all budgeted by {@link EmoteSession}.
 * To use a client animation mod instead (e.g. Emotecraft), replace a script with a command dispatch.
 */
public final class Scripts {
    private Scripts() { }

    // Brand palette
    static final int CYAN = 0x00E5FF, TURQ = 0x1DE9B6, GREEN = 0x34E8A0, BLUE = 0x3D7BFF, PURPLE = 0xB04DFF,
            GOLD = 0xFFC933, WHITE = 0xFFFFFF, PINK = 0xFF7AB8, BROWN = 0x8B5A2B, MAGENTA = 0xFF3DCB;
    private static final int[] CONFETTI = {CYAN, GREEN, GOLD, PINK, PURPLE, WHITE};

    private static final Map<String, Script> MAP = new HashMap<>();
    private static final Set<String> MOVERS = Set.of("moonwalk");
    private static final Script GENERIC = s -> { if (s.t % 10 == 0) s.swing(true); };

    public static Script of(String id) { return MAP.getOrDefault(id, GENERIC); }
    public static boolean movesPlayer(String id) { return MOVERS.contains(id); }

    private static float f(double d) { return (float) d; }
    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    private static double rnd(double a, double b) { return ThreadLocalRandom.current().nextDouble(a, b); }

    /** Expanding ring shockwave helper (rings stored in state as start ticks). */
    @SuppressWarnings("unchecked")
    private static void shockwaves(EmoteSession s, int every, int life, double speed, int rgb) {
        java.util.List<Integer> rings = (java.util.List<Integer>) s.state.computeIfAbsent("rings", k -> new java.util.ArrayList<Integer>());
        if (s.t % every == 0) rings.add(s.t);
        rings.removeIf(st -> s.t - st > life);
        Location c = s.p.getLocation();
        for (int st : rings) s.ring(c, rgb, 1.1f, 0.4 + (s.t - st) * speed, 18, 0, 0.1);
    }

    static {
        // 1 ── Coconut Wave ────────────────────────────────────────────────
        MAP.put("coconut_wave", s -> {
            int t = s.t;
            if (t == 0) { s.sound("block.note_block.chime", 0.8f, 1.3f); s.sound("entity.villager.yes", 0.5f, 1.5f); }
            if (t == 6) s.pop("<gradient:#00E5FF:#34E8A0><bold>Aloha!</bold></gradient>", 1.1f, 56, 0.015);
            if (t % 8 == 0) s.swing(true);
            if (t % 4 == 0) s.dust(s.rel(0.55, 1.7, 0.3), CYAN, 0.9f, 2, 0.15);
            if (t % 16 == 8) s.particle(Particle.HAPPY_VILLAGER, s.rel(0, 2.1, 0), 3, 0.4, 0.2, 0.4, 0);
        });

        // 2 ── Coconut Dance ───────────────────────────────────────────────
        MAP.put("coconut_dance", s -> {
            int t = s.t;
            float[] bass = {0.75f, 1.0f, 1.25f, 1.0f};
            if (t % 10 == 0) s.sound("block.note_block.bass", 0.9f, bass[(t / 10) % 4]);
            if (t % 20 == 10) s.sound("block.note_block.pling", 0.5f, 1.5f);
            if (t % 20 == 0) s.hop(0.26);
            if (t % 10 == 0) s.swing(true);
            if (t % 10 == 5) s.swing(false);
            if (t % 2 == 0) s.look(s.baseYaw + f(Math.sin(t * 0.3) * 28), s.basePitch);
            if (t % 4 == 0) s.particle(Particle.NOTE, s.rel(0, 2.1, 0), 1, 0.6, 0.3, 0.6, 1);
            if (t % 10 == 0) s.ring(s.p.getLocation(), TURQ, 1.0f, 0.9, 14, t * 0.1, 0.1);
        });

        // 3 ── Island Vibes ────────────────────────────────────────────────
        MAP.put("island_vibes", s -> {
            int t = s.t;
            float[] pent = {0.84f, 1.0f, 1.12f, 1.26f, 1.5f};
            if (t == 0) s.sound("block.conduit.ambient", 0.7f, 1.2f);
            if (t % 20 == 0) s.sound("block.note_block.flute", 0.7f, pent[(t / 20) % 5]);
            if (t % 3 == 0) s.look(s.baseYaw + f(Math.sin(t * 0.08) * 18), s.basePitch);
            if (t % 24 == 0) s.swing(false);
            if (t % 24 == 12) s.swing(true);
            double a = t * 0.12;
            for (int k = 0; k < 2; k++) {
                double aa = a + k * Math.PI;
                s.dust(s.p.getLocation().add(Math.cos(aa), 1.0 + 0.4 * Math.sin(t * 0.1 + k), Math.sin(aa)), k == 0 ? GREEN : TURQ, 1.0f, 1, 0.02);
            }
            if (t % 6 == 0) s.particle(Particle.CHERRY_LEAVES, s.rel(0, 2.6, 0), 2, 0.9, 0.2, 0.9, 0);
        });

        // 4 ── Coconut Flex ────────────────────────────────────────────────
        MAP.put("coconut_flex", s -> {
            int t = s.t;
            if (t == 0 || t == 5 || t == 10) { s.swing(true); s.swing(false); s.sound("entity.player.attack.strong", 0.7f, 0.8f + t * 0.03f); }
            if (t == 12) {
                s.particle(Particle.FIREWORK, s.rel(0, 1.3, 0.3), 24, 0.1, 0.1, 0.1, 0.18);
                s.sound("entity.player.levelup", 0.8f, 1.2f);
                s.pop("<gradient:#FFC933:#FF8A00><bold>FLEX!</bold></gradient>", 1.3f, 42, 0.02);
            }
            if (t > 12 && t % 3 == 0) {
                s.particle(Particle.END_ROD, s.rel(0.55, 1.4, 0.1), 1, 0.1, 0.1, 0.1, 0.01);
                s.particle(Particle.END_ROD, s.rel(-0.55, 1.4, 0.1), 1, 0.1, 0.1, 0.1, 0.01);
            }
        });

        // 5 ── Tropical Spin ───────────────────────────────────────────────
        MAP.put("tropical_spin", s -> {
            int t = s.t;
            if (t == 0) s.sound("entity.player.attack.sweep", 0.8f, 0.8f);
            if (t % 15 == 0 && t > 0) s.sound("entity.player.attack.sweep", 0.6f, 0.9f + t * 0.006f);
            double angle = 720.0 * smooth(t / (double) (s.dur - 1));
            s.look(s.baseYaw + f(angle), s.basePitch);
            if (t % 20 == 0) s.hop(0.3);
            for (int k = 0; k < 2; k++) {
                double a = t * 0.55 + k * Math.PI;
                double y = ((t * 0.07) + k * 0.5) % 1.0 * 2.0;
                s.dust(s.p.getLocation().add(Math.cos(a) * 0.9, y, Math.sin(a) * 0.9), k == 0 ? CYAN : GREEN, 1.0f, 1, 0.0);
            }
            if (t % 3 == 0) s.particle(Particle.CLOUD, s.p.getLocation().add(0, 0.1, 0), 1, 0.4, 0.0, 0.4, 0.01);
            if (t == s.dur - 1) s.sound("block.amethyst_block.chime", 0.8f, 1.4f);
        });

        // 6 ── Surf's Up ───────────────────────────────────────────────────
        MAP.put("surfs_up", s -> {
            int t = s.t;
            ItemDisplay board = (ItemDisplay) s.state.get("board");
            if (board == null) {
                board = s.item(s.p.getLocation().add(0, 0.08, 0), s.model("fx/surfboard"), 1f);
                s.state.put("board", board);
                s.sound("entity.dolphin.splash", 0.9f, 1.0f);
            }
            float tilt = f(Math.sin(t * 0.18) * 0.16);
            if (t % 3 == 0) {
                Location bl = s.p.getLocation().add(0, 0.08, 0);
                bl.setYaw(s.baseYaw + 90f);
                board.teleport(bl);
                board.setTransformation(new Transformation(new Vector3f(),
                        new Quaternionf().rotateZ(tilt).rotateX(f(-Math.PI / 2)),
                        new Vector3f(2.4f, 2.4f, 1f), new Quaternionf()));
            }
            if (t % 12 == 0) { s.swing(true); s.swing(false); }
            if (t % 20 == 0) s.sound("block.water.ambient", 0.7f, 1.2f);
            if (t % 2 == 0) {
                for (int i = -5; i <= 5; i++) {
                    double y = 0.15 + 0.28 * (0.5 + 0.5 * Math.sin(t * 0.3 + i * 0.7));
                    Location l = s.rel(i * 0.4, y, -1.0);
                    s.particle(Particle.DUST_COLOR_TRANSITION, l, 1, 0, 0, 0, 0,
                            new Particle.DustTransition(Color.fromRGB(CYAN), Color.fromRGB(WHITE), 1.1f));
                }
            }
            if (t % 5 == 0) s.particle(Particle.SPLASH, s.rel(0, 0.2, 0.9), 4, 0.5, 0.1, 0.1, 0.05);
        });

        // 7 ── Coconut Laugh ───────────────────────────────────────────────
        MAP.put("coconut_laugh", s -> {
            int t = s.t;
            if (t == 0) s.sound("entity.parrot.ambient", 0.6f, 1.8f);
            if (t % 2 == 0) s.look(s.baseYaw, s.basePitch + f(Math.sin(t * 1.3) * 14));
            if (t % 6 == 0) { s.swing(true); s.swing(false); }
            if (t % 16 == 0) s.hop(0.2);
            if (t % 12 == 4 && t < 60) {
                String[] colors = {"#00E5FF", "#34E8A0", "#FFC933", "#FF7AB8"};
                String c = colors[(t / 12) % 4];
                s.pop("<" + c + "><bold>HA!</bold></" + c + ">", 1.2f, 30, 0.04);
                s.sound("entity.villager.ambient", 0.5f, 1.8f);
            }
            if (t % 5 == 0) s.dust(s.rel(0, 1.6, 0.3), 0xFFE066, 0.8f, 1, 0.3);
        });

        // 8 ── Island King ─────────────────────────────────────────────────
        MAP.put("island_king", s -> {
            int t = s.t;
            ItemDisplay crown = (ItemDisplay) s.state.get("crown");
            if (crown == null) {
                crown = s.item(s.p.getLocation().add(0, 2.4, 0), s.model("fx/crown"), 0.9f);
                s.state.put("crown", crown);
                s.sound("block.bell.use", 0.9f, 0.8f);
            }
            Location cl = s.p.getLocation().add(0, 2.35 + Math.sin(t * 0.12) * 0.08, 0);
            cl.setYaw(t * 12f);
            crown.teleport(cl);
            if (t == 10 || t % 40 == 0) s.swing(true);
            if (t < 40) s.ring(s.p.getLocation(), GOLD, 1.2f, 0.5 + t * 0.04, 20, t * 0.2, 0.1);
            if (t % 2 == 0) {
                double a = t * 0.3;
                s.particle(Particle.DUST_COLOR_TRANSITION, s.p.getLocation().add(Math.cos(a) * 0.5, 0.2 + (t % 30) * 0.08, Math.sin(a) * 0.5), 1, 0, 0, 0, 0,
                        new Particle.DustTransition(Color.fromRGB(GOLD), Color.fromRGB(WHITE), 1.0f));
            }
            if (t == 30) {
                s.particle(Particle.TOTEM_OF_UNDYING, s.rel(0, 1.3, 0), 25, 0.2, 0.3, 0.2, 0.35);
                s.sound("entity.player.levelup", 0.9f, 0.9f);
                s.sound("entity.firework_rocket.twinkle", 0.7f, 1.0f);
            }
            if (t == 20) s.pop("<gradient:#FFC933:#FFF3B0><bold>THE ISLAND KING</bold></gradient>", 1.2f, 70, 0.012);
        });

        // 9 ── Neon Shuffle ────────────────────────────────────────────────
        MAP.put("neon_shuffle", s -> {
            int t = s.t;
            boolean beat = t % 6 == 0;
            if (beat) {
                int n = t / 6;
                s.look(s.baseYaw + (n % 2 == 0 ? 35f : -35f), s.basePitch);
                s.swing(n % 2 == 0);
                s.sound("block.note_block.bit", 0.7f, new float[]{1.0f, 1.19f, 1.5f, 1.19f}[n % 4]);
                if (n % 2 == 0) s.sound("block.note_block.basedrum", 0.8f, 1.0f);
                for (int gx = -1; gx <= 1; gx++) for (int gz = -1; gz <= 1; gz++) {
                    boolean on = (gx + gz + n) % 2 == 0;
                    s.dust(s.p.getLocation().add(gx * 0.8, 0.05, gz * 0.8), on ? CYAN : MAGENTA, 1.2f, 2, 0.1);
                }
                s.particle(Particle.ELECTRIC_SPARK, s.p.getLocation().add(0, 0.1, 0), 4, 0.4, 0.05, 0.4, 0.05);
            }
            if (t % 12 == 0) s.hop(0.18);
        });

        // 10 ── Hologram Pose ──────────────────────────────────────────────
        MAP.put("hologram_pose", s -> {
            int t = s.t;
            ItemDisplay a = (ItemDisplay) s.state.get("h0");
            ItemDisplay b = (ItemDisplay) s.state.get("h1");
            if (a == null) {
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                head.editMeta(SkullMeta.class, m -> m.setOwningPlayer(s.p));
                a = s.item(s.p.getLocation().add(1.4, 1.3, 0), head, 0.7f);
                b = s.item(s.p.getLocation().add(-1.4, 1.3, 0), head, 0.7f);
                for (ItemDisplay d : new ItemDisplay[]{a, b}) { d.setGlowing(true); d.setGlowColorOverride(Color.AQUA); }
                s.state.put("h0", a); s.state.put("h1", b);
                TextDisplay label = s.text(s.p.getLocation().add(0, 2.5, 0), "<aqua><bold>[ HOLOGRAM ]</bold></aqua>", 0.9f);
                s.state.put("label", label);
                s.sound("block.conduit.activate", 0.8f, 1.4f);
                s.swing(true);
            }
            double ang = t * 0.12;
            for (int k = 0; k < 2; k++) {
                ItemDisplay d = k == 0 ? a : b;
                double aa = ang + k * Math.PI;
                Location l = s.p.getLocation().add(Math.cos(aa) * 1.4, 1.3 + Math.sin(t * 0.15 + k) * 0.1, Math.sin(aa) * 1.4);
                l.setYaw(f(Math.toDegrees(aa) + 90));
                d.teleport(l);
            }
            double y = (t % 40) / 40.0 * 2.1;
            s.ring(s.p.getLocation(), CYAN, 1.0f, 0.7, 12, t * 0.2, y);
            if (t % 4 == 0) s.particle(Particle.ELECTRIC_SPARK, s.p.getLocation().add(0, y, 0), 2, 0.5, 0.02, 0.5, 0.02);
            if (t % 8 == 0) s.ring(s.p.getLocation(), BLUE, 1.0f, 1.4, 16, t * 0.05, 0.05);
            if (t % 40 == 0) s.sound("block.conduit.ambient", 0.6f, 1.6f);
            if (t % 20 == 0) s.swing(t % 40 == 0);
        });

        // 11 ── Coconut Drop ───────────────────────────────────────────────
        MAP.put("coconut_drop", s -> {
            int t = s.t;
            ItemDisplay c = (ItemDisplay) s.state.get("coconut");
            if (t < 10) { if (t == 0) s.sound("entity.bat.takeoff", 0.5f, 0.7f); return; }
            if (c == null) {
                c = s.item(s.p.getLocation().add(0, 7, 0), s.model("fx/coconut"), 0.8f);
                s.state.put("coconut", c);
                s.state.put("y", 7.0); s.state.put("vy", 0.0); s.state.put("hits", 0);
                s.sound("entity.arrow.shoot", 0.4f, 0.6f);
            }
            int hits = (Integer) s.state.get("hits");
            double y = (Double) s.state.get("y"), vy = (Double) s.state.get("vy");
            if (hits < 3) {
                vy -= 0.09; y += vy;
                if (y <= 2.0) {
                    y = 2.0; hits++;
                    vy = hits == 1 ? 0.5 : hits == 2 ? 0.22 : 0;
                    s.sound("block.wood.break", 0.9f, 0.7f + hits * 0.2f);
                    s.dust(s.p.getLocation().add(0, 2.1, 0), BROWN, 1.3f, 8, 0.3);
                    s.particle(Particle.CLOUD, s.p.getLocation().add(0, 2.1, 0), 4, 0.2, 0.1, 0.2, 0.05);
                    if (hits == 1) {
                        s.pop("<gradient:#C58A4A:#FFE9B0><bold>BONK!</bold></gradient>", 1.3f, 36, 0.03);
                        s.sound("entity.player.hurt", 0.35f, 1.7f);
                        s.swing(true); s.swing(false); s.hop(0.3);
                    }
                    if (hits == 3) {
                        s.dust(s.p.getLocation().add(0, 2.1, 0), WHITE, 1.2f, 18, 0.4);
                        s.particle(Particle.HAPPY_VILLAGER, s.p.getLocation().add(0, 2.2, 0), 6, 0.4, 0.3, 0.4, 0);
                        s.sound("entity.item.pickup", 0.8f, 1.3f);
                        s.sound("entity.firework_rocket.twinkle", 0.6f, 1.2f);
                    }
                }
            } else { y = 2.0; }
            s.state.put("y", y); s.state.put("vy", vy); s.state.put("hits", hits);
            Location l = s.p.getLocation().add(0, y, 0);
            l.setYaw(t * 18f);
            c.teleport(l);
            if (hits >= 3 && t > 50 && t % 10 == 0) { s.swing(true); s.swing(false); s.hop(0.22); }
        });

        // 12 ── Cyber Wave ─────────────────────────────────────────────────
        MAP.put("cyber_wave", s -> {
            int t = s.t;
            TextDisplay txt = (TextDisplay) s.state.get("txt");
            if (txt == null) {
                txt = s.text(s.p.getLocation().add(0, 2.6, 0), "<aqua>HELLO_WORLD", 1.0f);
                s.state.put("txt", txt);
                s.sound("block.beacon.power_select", 0.7f, 1.7f);
            }
            if (t % 3 == 0) {
                String base = "HELLO_WORLD", glitch = "#@%&$01?";
                StringBuilder sb = new StringBuilder();
                for (char ch : base.toCharArray()) {
                    boolean g = ch != '_' && ThreadLocalRandom.current().nextInt(10) == 0;
                    sb.append(g ? glitch.charAt(ThreadLocalRandom.current().nextInt(glitch.length())) : ch);
                }
                txt.text(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                        .deserialize((t % 9 == 0 ? "<white>" : "<aqua>") + sb));
                Location tl = s.p.getLocation().add(0, 2.6, 0);
                txt.teleport(tl);
            }
            if (t % 10 == 0) s.swing(true);
            if (t % 15 == 0) s.sound("block.note_block.bit", 0.6f, 1.2f + (t % 30 == 0 ? 0.3f : 0f));
            shockwaves(s, 15, 14, 0.2, CYAN);
            if (t % 4 == 0) s.particle(Particle.ELECTRIC_SPARK, s.rel(0.5, 1.7, 0.3), 2, 0.2, 0.2, 0.2, 0.05);
        });

        // 13 ── Paradise Aura ──────────────────────────────────────────────
        MAP.put("paradise_aura", s -> {
            int t = s.t;
            if (t == 0) { s.sound("block.conduit.activate", 0.7f, 1.6f); s.swing(true); s.swing(false); }
            int[] cols = {TURQ, GREEN, PINK};
            for (int k = 0; k < 3; k++) {
                double a = t * 0.2 + k * Math.PI * 2 / 3;
                double y = (t * 0.035 + k / 3.0) % 1.0 * 2.2;
                double r = 0.95 - 0.3 * (y / 2.2);
                s.dust(s.p.getLocation().add(Math.cos(a) * r, y, Math.sin(a) * r), cols[k], 1.1f, 1, 0.0);
            }
            if (t % 5 == 0) s.particle(Particle.CHERRY_LEAVES, s.rel(0, 2.5, 0), 2, 0.8, 0.2, 0.8, 0);
            if (t % 10 == 0) s.particle(Particle.GLOW, s.p.getLocation().add(0, 0.2, 0), 6, 0.8, 0.05, 0.8, 0.02);
            if (t % 40 == 0) s.sound("block.amethyst_block.chime", 0.7f, 0.9f + (t / 40) * 0.1f);
            if (t % 20 == 10) s.particle(Particle.END_ROD, s.p.getLocation().add(0, 1, 0), 3, 0.6, 0.8, 0.6, 0.01);
        });

        // 14 ── Victory Burst ──────────────────────────────────────────────
        MAP.put("victory_burst", s -> {
            int t = s.t;
            Location chest = s.p.getLocation().add(0, 1.2, 0);
            if (t == 0) s.sound("block.respawn_anchor.charge", 0.8f, 1.2f);
            if (t < 20) {
                double r = 0.4 + (20 - t) * 0.12;
                for (int i = 0; i < 4; i++) {
                    Vector v = new Vector(rnd(-1, 1), rnd(-1, 1), rnd(-1, 1)).normalize().multiply(r);
                    s.particle(Particle.END_ROD, chest.clone().add(v), 1, 0, 0, 0, 0);
                }
                if (t == 14) s.sound("entity.firework_rocket.launch", 0.7f, 1.0f);
            } else if (t == 20) {
                s.particle(Particle.FIREWORK, chest, 60, 0.05, 0.05, 0.05, 0.35);
                s.particle(Particle.TOTEM_OF_UNDYING, chest, 30, 0.2, 0.3, 0.2, 0.4);
                s.sound("entity.firework_rocket.blast", 1.0f, 1.0f);
                s.sound("entity.firework_rocket.large_blast", 0.8f, 1.1f);
                s.sound("entity.firework_rocket.twinkle", 0.8f, 1.0f);
                s.swing(true); s.swing(false); s.hop(0.42);
            } else if (t > 20) {
                for (int i = 0; i < 3; i++) {
                    Location l = s.p.getLocation().add(rnd(-1.6, 1.6), 3.4 - (t - 20) * 0.07 + rnd(0, 0.5), rnd(-1.6, 1.6));
                    s.dust(l, CONFETTI[ThreadLocalRandom.current().nextInt(CONFETTI.length)], 1.1f, 1, 0.0);
                }
            }
        });

        // 15 ── Moonwalk ───────────────────────────────────────────────────
        MAP.put("moonwalk", s -> {
            int t = s.t;
            double ease = Math.max(0, Math.min(1.0, Math.min(t / 10.0, (s.dur - 1 - t) / 10.0)));
            double yr = Math.toRadians(s.p.getLocation().getYaw());
            Vector v = s.p.getVelocity();
            // backwards = opposite of the look direction (-sin, cos); legs animate from the movement, head stays forward
            s.p.setVelocity(new Vector(Math.sin(yr) * 0.2 * ease, v.getY(), -Math.cos(yr) * 0.2 * ease));
            if (t % 10 == 0) s.sound("block.note_block.bass", 0.9f, new float[]{0.6f, 0.7f, 0.8f, 0.7f}[(t / 10) % 4]);
            if (t % 10 == 5) s.sound("block.note_block.hat", 0.6f, 1.0f);
            if (t % 2 == 0) {
                s.particle(Particle.ELECTRIC_SPARK, s.p.getLocation().add(0, 0.05, 0), 2, 0.2, 0.0, 0.2, 0.02);
                s.particle(Particle.DUST_COLOR_TRANSITION, s.p.getLocation().add(0, 0.1, 0), 1, 0.15, 0, 0.15, 0,
                        new Particle.DustTransition(Color.fromRGB(WHITE), Color.fromRGB(CYAN), 1.0f));
            }
            if (t % 20 == 0) s.swing(true);
        });

        // 16 ── Legendary Coconut ──────────────────────────────────────────
        MAP.put("legendary_coconut", s -> {
            int t = s.t;
            ItemDisplay main = (ItemDisplay) s.state.get("main");
            if (main == null) {
                main = s.item(s.p.getLocation().add(0, 2.6, 0), s.model("fx/coconut"), 1.7f);
                main.setGlowing(true); main.setGlowColorOverride(Color.fromRGB(GOLD));
                s.state.put("main", main);
                for (int k = 0; k < 3; k++) {
                    ItemDisplay m = s.item(s.p.getLocation().add(0, 3, 0), s.model("fx/coconut"), 0.6f);
                    m.setGlowing(true); m.setGlowColorOverride(Color.fromRGB(GOLD));
                    s.state.put("orb" + k, m);
                }
                s.sound("block.beacon.activate", 0.8f, 0.8f);
                s.sound("entity.player.levelup", 0.8f, 0.7f);
            }
            double rise = smooth(t / 60.0) * 1.0 + Math.sin(t * 0.08) * 0.08;
            Location ml = s.p.getLocation().add(0, 2.4 + rise, 0);
            ml.setYaw(t * 8f);
            main.teleport(ml);
            for (int k = 0; k < 3; k++) {
                double a = t * 0.1 + k * Math.PI * 2 / 3;
                Location ol = s.p.getLocation().add(Math.cos(a) * 1.5, 2.9 + rise + Math.sin(t * 0.2 + k) * 0.15, Math.sin(a) * 1.5);
                ol.setYaw(t * -14f);
                ((ItemDisplay) s.state.get("orb" + k)).teleport(ol);
            }
            if (t % 2 == 0) {
                for (int i = 0; i < 4; i++) {
                    double y = ((t * 0.12) + i) % 4.0;
                    Location col = s.p.getLocation().add(0, y, 0);
                    if (i % 2 == 0) s.particle(Particle.END_ROD, col, 1, 0.12, 0, 0.12, 0);
                    else s.dust(col, GOLD, 1.2f, 1, 0.12);
                }
            }
            shockwaves(s, 30, 20, 0.16, GOLD);
            if (t == 60) s.sound("block.beacon.power_select", 0.8f, 0.7f);
            if (t == 120) {
                Location top = s.p.getLocation().add(0, 3.4, 0);
                s.particle(Particle.TOTEM_OF_UNDYING, top, 60, 0.3, 0.3, 0.3, 0.5);
                s.particle(Particle.FIREWORK, top, 60, 0.2, 0.2, 0.2, 0.3);
                s.sound("ui.toast.challenge_complete", 1.0f, 1.0f);
                s.sound("entity.firework_rocket.large_blast", 0.9f, 0.9f);
                s.sound("block.bell.use", 0.9f, 0.6f);
                s.pop("<gradient:#FFC933:#FFF3B0><bold>LEGENDARY COCONUT</bold></gradient>", 1.5f, 80, 0.01);
                s.swing(true); s.swing(false); s.hop(0.4);
            }
            if (t > 120 && t % 2 == 0) {
                s.dust(s.p.getLocation().add(rnd(-1.5, 1.5), 4.0 - ((t - 120) % 40) * 0.09, rnd(-1.5, 1.5)), GOLD, 1.0f, 1, 0.0);
            }
        });
    }
}
