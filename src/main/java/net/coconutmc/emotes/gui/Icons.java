package net.coconutmc.emotes.gui;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static net.coconutmc.emotes.Messages.ph;

/** Builds menu items. Visuals come from item models in the pack (cocoa beans is just the fallback look). */
public final class Icons {
    public enum Mode { WHEEL, COLLECTION }

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final CoconutEmotes plugin;

    public Icons(CoconutEmotes plugin) { this.plugin = plugin; }

    public static Component plain(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public ItemStack ui(String model, Component name, List<Component> lore, int amount, boolean glint) {
        ItemStack it = new ItemStack(Material.COCOA_BEANS, Math.max(1, Math.min(64, amount)));
        it.editMeta(m -> {
            m.setItemModel(new NamespacedKey("coconutmc", model));
            m.displayName(plain(name));
            if (lore != null && !lore.isEmpty()) {
                List<Component> l = new ArrayList<>();
                for (Component c : lore) l.add(plain(c));
                m.lore(l);
            }
            if (glint) m.setEnchantmentGlintOverride(true);
        });
        return it;
    }

    public ItemStack ui(String model, String nameKey, String loreKey, TagResolver... r) {
        var msg = plugin.messages();
        return ui(model, msg.get(nameKey, r), loreKey == null ? null : msg.list(loreKey, r), 1, false);
    }

    /** An emote icon. Owned = full colour + rarity frame; locked = darkened with a padlock. */
    public ItemStack emote(Player p, Emote e, Mode mode, boolean equipped, boolean glint, int targetSlot) {
        var msg = plugin.messages();
        boolean owned = plugin.service().owns(p, e);
        String model = "emote/" + e.rarity.key() + "/" + e.id + (owned ? "" : "_locked");

        List<Component> lore = new ArrayList<>();
        for (String line : e.description) lore.add(MM.deserialize("<gray>" + line));
        lore.add(Component.empty());
        lore.add(e.rarity.badge());
        if (equipped) lore.add(msg.get("gui.status-equipped"));
        else if (owned) lore.add(msg.get("gui.status-owned"));
        else lore.add(msg.get("gui.status-locked", ph("hint", plugin.service().unlockHint(e))));
        lore.add(Component.empty());
        String hint = mode == Mode.WHEEL ? "gui.hint-wheel" : owned ? "gui.hint-collection-owned" : "gui.hint-collection-locked";
        lore.addAll(msg.list(hint, ph("slot", String.valueOf(targetSlot + 1))));

        Component name = e.name.colorIfAbsent(e.rarity.color());
        return ui(model, name, lore, 1, glint || equipped);
    }

    public ItemStack emptySlot(int slot) {
        var msg = plugin.messages();
        return ui("ui/empty_slot", msg.get("gui.slot-empty-name", ph("slot", String.valueOf(slot + 1))),
                msg.list("gui.slot-empty-lore"), 1, false);
    }

    public ItemStack logo() {
        var msg = plugin.messages();
        return ui("ui/logo", msg.get("gui.center-name"), msg.list("gui.center-lore"), 1, false);
    }
}
