package net.coconutmc.emotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.time.LocalDate;
import java.util.List;

/** Immutable emote definition loaded from emotes.yml. */
public final class Emote {

    public static final class Unlock {
        public final boolean free;
        public final String permission;   // never null
        public final double price;
        public final String advancement;  // "" = none
        public final String event;        // "" = none
        public final int[] from;          // {month, day} or null
        public final int[] to;
        public final String hint;         // "" = generate

        public Unlock(boolean free, String permission, double price, String advancement, String event,
                      int[] from, int[] to, String hint) {
            this.free = free; this.permission = permission; this.price = price;
            this.advancement = advancement; this.event = event; this.from = from; this.to = to; this.hint = hint;
        }

        public boolean hasSeason() { return from != null && to != null; }

        /** True when there is no season or today is inside it (wraps over new year). */
        public boolean inSeason(LocalDate d) {
            if (!hasSeason()) return true;
            int today = d.getMonthValue() * 100 + d.getDayOfMonth();
            int a = from[0] * 100 + from[1], b = to[0] * 100 + to[1];
            return a <= b ? (today >= a && today <= b) : (today >= a || today <= b);
        }
    }

    private static final MiniMessage MM = MiniMessage.miniMessage();

    public final String id;
    public final Component name;
    public final String plainName;
    public final List<String> description;
    public final Rarity rarity;
    public final int duration;
    public final boolean sound;
    public final double density;
    public final String startSound;
    public final String endSound;
    public final Unlock unlock;

    public Emote(String id, String nameMini, List<String> description, Rarity rarity, int duration,
                 boolean sound, double density, String startSound, String endSound, Unlock unlock) {
        this.id = id;
        this.name = MM.deserialize(nameMini);
        this.plainName = PlainTextComponentSerializer.plainText().serialize(this.name);
        this.description = description;
        this.rarity = rarity;
        this.duration = duration;
        this.sound = sound;
        this.density = density;
        this.startSound = startSound;
        this.endSound = endSound;
        this.unlock = unlock;
    }

    /** Permission node that grants this emote (rank rewards). */
    public String permissionNode() {
        return unlock.permission.isEmpty() ? "coconutmc.emote.access." + id : unlock.permission;
    }
}
