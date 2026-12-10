package net.coconutmc.emotes;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Locale;

/** Emote rarities. The glyph characters live in the resource pack font (rarity icons). */
public enum Rarity {
    COMMON("Common", 0x00E5FF, '\uE010'),
    RARE("Rare", 0x3D7BFF, '\uE011'),
    EPIC("Epic", 0xB04DFF, '\uE012'),
    LEGENDARY("Legendary", 0xFFC933, '\uE013');

    /** The pack's custom font (coconutmc:gui). */
    public static final Key FONT = Key.key("coconutmc", "gui");

    private final String display;
    private final TextColor color;
    private final char glyph;

    Rarity(String display, int rgb, char glyph) {
        this.display = display;
        this.color = TextColor.color(rgb);
        this.glyph = glyph;
    }

    public String display() { return display; }
    public TextColor color() { return color; }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    /** [glyph] COMMON – glyph is the glowing rarity icon from the pack. */
    public Component badge() {
        return Component.empty()
                .append(Component.text(String.valueOf(glyph)).font(FONT).color(NamedTextColor.WHITE))
                .append(Component.text(" " + display.toUpperCase(Locale.ROOT)).color(color)
                        .decoration(TextDecoration.BOLD, true));
    }

    public static Rarity parse(String s) {
        if (s == null) return COMMON;
        try { return valueOf(s.trim().toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return COMMON; }
    }
}
