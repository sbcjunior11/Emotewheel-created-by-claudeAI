package net.coconutmc.emotes.net;

import net.coconutmc.emotes.CoconutEmotes;
import net.coconutmc.emotes.Emote;
import net.coconutmc.emotes.data.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side of the optional companion-mod protocol (channel "coconutmc:emotes").
 * A client mod can bind a real keybind (default G) and draw a true radial wheel; see
 * docs/COMPANION_MOD_PROTOCOL.md. Vanilla clients never register the channel and are unaffected.
 */
public final class ClientChannel implements PluginMessageListener {
    public static final String CHANNEL = "coconutmc:emotes";
    public static final int VERSION = 1;
    // server -> client
    private static final int S_SYNC = 0x01;
    // client -> server
    private static final int C_REQUEST_WHEEL = 0x10, C_PLAY = 0x11, C_CANCEL = 0x12, C_PREVIEW = 0x13;

    private final CoconutEmotes plugin;
    private final Set<UUID> modded = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastMsg = new ConcurrentHashMap<>();

    public ClientChannel(CoconutEmotes plugin) { this.plugin = plugin; }

    public void register() {
        if (!plugin.settings().companion) return;
        var m = plugin.getServer().getMessenger();
        m.registerOutgoingPluginChannel(plugin, CHANNEL);
        m.registerIncomingPluginChannel(plugin, CHANNEL, this);
    }

    public void unregister() {
        var m = plugin.getServer().getMessenger();
        m.unregisterOutgoingPluginChannel(plugin, CHANNEL);
        m.unregisterIncomingPluginChannel(plugin, CHANNEL, this);
        modded.clear();
    }

    public boolean has(Player p) { return modded.contains(p.getUniqueId()); }

    public void markPresent(Player p) {
        if (!plugin.settings().companion) return;
        modded.add(p.getUniqueId());
        sync(p, false);
    }

    public void forget(Player p) { modded.remove(p.getUniqueId()); lastMsg.remove(p.getUniqueId()); }

    public void sync(Player p) { sync(p, false); }

    /** Sends the 8 equipped slots. open=true tells the mod to show its wheel immediately. */
    public void sync(Player p, boolean open) {
        if (!has(p)) return;
        PlayerData d = plugin.storage().get(p);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            out.writeByte(S_SYNC);
            out.writeByte(VERSION);
            out.writeUTF(plugin.settings().companionKey);
            out.writeBoolean(open);
            out.writeByte(8);
            for (int i = 0; i < 8; i++) {
                Emote e = plugin.registry().get(d.equipped[i]);
                out.writeBoolean(e != null);
                if (e == null) continue;
                out.writeUTF(e.id);
                out.writeUTF(e.plainName);
                out.writeUTF(e.description.isEmpty() ? "" : e.description.get(0));
                out.writeByte(e.rarity.ordinal());
                out.writeInt(e.rarity.color().value());
                out.writeBoolean(plugin.service().owns(p, e));
            }
            p.sendPluginMessage(plugin, CHANNEL, bos.toByteArray());
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not build sync packet: " + ex.getMessage());
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player p, byte @NotNull [] message) {
        if (!CHANNEL.equals(channel) || !plugin.settings().companion || message.length == 0 || message.length > 16) return;
        long now = System.currentTimeMillis();
        Long last = lastMsg.put(p.getUniqueId(), now);
        if (last != null && now - last < 100) return; // rate limit: 10 packets/s
        modded.add(p.getUniqueId());
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
            int op = in.readUnsignedByte();
            switch (op) {
                case C_REQUEST_WHEEL -> sync(p, true);
                case C_CANCEL -> plugin.manager().stop(p, true);
                case C_PLAY, C_PREVIEW -> {
                    int slot = in.readUnsignedByte();
                    if (slot > 7) return;
                    Emote e = plugin.registry().get(plugin.storage().get(p).equipped[slot]);
                    if (e != null) plugin.manager().play(p, e, op == C_PREVIEW);
                }
                default -> { }
            }
        } catch (IOException ignored) { }
    }
}
