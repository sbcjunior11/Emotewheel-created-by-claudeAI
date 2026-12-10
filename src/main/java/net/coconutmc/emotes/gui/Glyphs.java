package net.coconutmc.emotes.gui;

import net.coconutmc.emotes.Rarity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * Inventory titles that draw the pack's custom GUI backgrounds.
 * \uE0F0 is a -8px "space" glyph that moves the cursor from the title origin (x=8) to the panel's left edge,
 * \uE000 / \uE001 are 256x256 bitmap glyphs (wheel.png / menu.png) that cover the whole container.
 * Without the resource pack the player simply sees two unknown-glyph boxes in a normal chest GUI.
 */
public final class Glyphs {
    private Glyphs() { }

    public static final Component WHEEL_TITLE = Component.text("\uE0F0\uE000", NamedTextColor.WHITE).font(Rarity.FONT);
    public static final Component MENU_TITLE = Component.text("\uE0F0\uE001", NamedTextColor.WHITE).font(Rarity.FONT);
}
