package net.coconutmc.emotes.command;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

import static net.coconutmc.emotes.Messages.ph;

public final class EmoteCommand implements CommandExecutor, TabCompleter {
    private static final List<String> PLAYER_SUBS = List.of("menu", "equip", "unequip", "preview", "play", "stop", "toggle", "list");
    private static final List<String> ADMIN_SUBS = List.of("reload", "give", "unlock", "lock");

    private final CoconutEmotes plugin;

    public EmoteCommand(CoconutEmotes plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, String @NotNull [] a) {
        var msg = plugin.messages();
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);

        // admin commands (usable from console)
        if (ADMIN_SUBS.contains(sub)) {
            if (!sender.hasPermission("coconutmc.emote.admin")) { msg.send(sender, "generic.no-permission"); return true; }
            admin(sender, sub, a);
            return true;
        }

        if (!(sender instanceof Player p)) { msg.send(sender, "generic.players-only"); return true; }
        if (!p.hasPermission("coconutmc.emote.use")) { msg.send(p, "generic.no-permission"); return true; }

        switch (sub) {
            case "" -> plugin.openWheel(p);
            case "menu" -> plugin.collection().open(p);
            case "stop" -> plugin.manager().stop(p, true);
            case "list" -> list(p);
            case "toggle" -> toggle(p, a);
            case "unequip" -> {
                int slot = slotArg(a, 1);
                if (slot < 0) { msg.send(p, "equip.bad-slot"); return true; }
                plugin.service().unequip(p, slot);
                msg.send(p, "equip.unequipped", ph("slot", String.valueOf(slot + 1)));
            }
            case "equip" -> {
                Emote e = a.length > 1 ? plugin.registry().get(a[1]) : null;
                if (e == null) { msg.send(p, "generic.unknown-emote", ph("emote", a.length > 1 ? a[1] : "?")); return true; }
                int slot = -1;
                if (a.length > 2) { slot = slotArg(a, 2); if (slot < 0) { msg.send(p, "equip.bad-slot"); return true; } }
                if (!plugin.service().owns(p, e)) { msg.send(p, "equip.not-owned", ph("emote", e.name)); return true; }
                int used = plugin.service().equip(p, e, slot);
                if (used < 0) msg.send(p, "generic.data-loading");
                else msg.send(p, "equip.equipped", ph("emote", e.name), ph("slot", String.valueOf(used + 1)));
            }
            case "preview", "play" -> {
                Emote e = a.length > 1 ? plugin.registry().get(a[1]) : null;
                if (e == null) { msg.send(p, "generic.unknown-emote", ph("emote", a.length > 1 ? a[1] : "?")); return true; }
                plugin.manager().play(p, e, sub.equals("preview"));
            }
            default -> {
                // /emote <id> as a shortcut for /emote play <id>
                Emote e = plugin.registry().get(sub);
                if (e == null) { msg.send(p, "generic.unknown-emote", ph("emote", sub)); return true; }
                plugin.manager().play(p, e, false);
            }
        }
        return true;
    }

    private void admin(CommandSender s, String sub, String[] a) {
        var msg = plugin.messages();
        if (sub.equals("reload")) {
            plugin.reloadPlugin();
            msg.send(s, "generic.reloaded", ph("count", String.valueOf(plugin.registry().size())));
            return;
        }
        Player target = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        if (target == null) { msg.send(s, "generic.unknown-player", ph("player", a.length > 1 ? a[1] : "?")); return; }
        if (a.length < 3) { s.sendMessage("/emote " + sub + " <player> <emote" + (sub.equals("give") ? ">" : "|all>")); return; }
        if (!plugin.storage().get(target).loaded) { msg.send(s, "generic.data-loading"); return; }

        boolean all = a[2].equalsIgnoreCase("all") && !sub.equals("give");
        List<Emote> targets = new ArrayList<>();
        if (all) targets.addAll(plugin.registry().all());
        else {
            Emote e = plugin.registry().get(a[2]);
            if (e == null) { msg.send(s, "generic.unknown-emote", ph("emote", a[2])); return; }
            targets.add(e);
        }

        int changed = 0;
        for (Emote e : targets) {
            switch (sub) {
                case "give" -> {
                    if (plugin.service().unlock(target, e, true)) {
                        changed++;
                        PlayerData d = plugin.storage().get(target);
                        boolean equipped = false;
                        for (String id : d.equipped) if (e.id.equals(id)) equipped = true;
                        if (!equipped) for (int i = 0; i < 8; i++) if (d.equipped[i] == null) { plugin.service().equip(target, e, i); break; }
                        msg.send(s, "unlock.given", ph("emote", e.name), ph("player", target.getName()));
                    } else msg.send(s, "unlock.already", ph("emote", e.name), ph("player", target.getName()));
                }
                case "unlock" -> { if (plugin.service().unlock(target, e, !all)) changed++; }
                case "lock" -> { if (plugin.service().lock(target, e)) changed++; }
                default -> { }
            }
        }
        if (all) msg.send(s, "unlock.all", ph("count", String.valueOf(changed)), ph("player", target.getName()));
        else if (!sub.equals("give")) {
            msg.send(s, sub.equals("unlock") ? "unlock.given" : "unlock.locked", ph("emote", targets.get(0).name), ph("player", target.getName()));
        }
    }

    private void list(Player p) {
        PlayerData d = plugin.storage().get(p);
        for (Emote e : plugin.registry().all()) {
            boolean owns = plugin.service().owns(p, e);
            p.sendMessage(net.kyori.adventure.text.Component.empty()
                    .append(e.rarity.badge()).append(net.kyori.adventure.text.Component.text("  "))
                    .append(e.name)
                    .append(net.kyori.adventure.text.Component.text(owns ? "  ✔" : "  ✖",
                            owns ? net.kyori.adventure.text.format.NamedTextColor.GREEN : net.kyori.adventure.text.format.NamedTextColor.RED)));
        }
    }

    private void toggle(Player p, String[] a) {
        PlayerData d = plugin.storage().get(p);
        if (!d.loaded) { plugin.messages().send(p, "generic.data-loading"); return; }
        String what = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "effects";
        if (what.startsWith("sound")) {
            d.sounds = !d.sounds;
            plugin.messages().send(p, d.sounds ? "settings.sounds-on" : "settings.sounds-off");
        } else {
            d.effects = !d.effects;
            plugin.messages().send(p, d.effects ? "settings.effects-on" : "settings.effects-off");
        }
        d.dirty = true;
        plugin.storage().saveAsync(d);
    }

    private static int slotArg(String[] a, int i) {
        if (a.length <= i) return -1;
        try { int n = Integer.parseInt(a[i]); return n >= 1 && n <= 8 ? n - 1 : -1; } catch (NumberFormatException e) { return -1; }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        List<String> out = new ArrayList<>();
        boolean admin = s.hasPermission("coconutmc.emote.admin");
        if (a.length == 1) {
            out.addAll(PLAYER_SUBS);
            if (admin) out.addAll(ADMIN_SUBS);
            out.addAll(plugin.registry().ids());
        } else {
            String sub = a[0].toLowerCase(Locale.ROOT);
            if (a.length == 2) {
                switch (sub) {
                    case "equip", "preview", "play" -> out.addAll(plugin.registry().ids());
                    case "unequip" -> out.addAll(List.of("1", "2", "3", "4", "5", "6", "7", "8"));
                    case "toggle" -> out.addAll(List.of("effects", "sounds"));
                    case "give", "unlock", "lock" -> { if (admin) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName())); }
                    default -> { }
                }
            } else if (a.length == 3) {
                switch (sub) {
                    case "equip" -> out.addAll(List.of("1", "2", "3", "4", "5", "6", "7", "8"));
                    case "give" -> { if (admin) out.addAll(plugin.registry().ids()); }
                    case "unlock", "lock" -> { if (admin) { out.add("all"); out.addAll(plugin.registry().ids()); } }
                    default -> { }
                }
            }
        }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
