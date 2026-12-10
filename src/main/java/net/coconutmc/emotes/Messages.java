package net.coconutmc.emotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class Messages {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final CoconutEmotes plugin;
    private YamlConfiguration yaml = new YamlConfiguration();

    public Messages(CoconutEmotes plugin) { this.plugin = plugin; }

    public void load() {
        yaml = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
    }

    public static TagResolver ph(String name, String value) { return Placeholder.unparsed(name, value); }
    public static TagResolver ph(String name, Component value) { return Placeholder.component(name, value); }

    public String raw(String key) { return yaml.getString(key, "<red>missing message: " + key); }

    /** Message without prefix. */
    public Component get(String key, TagResolver... r) { return MM.deserialize(raw(key), r); }

    public List<Component> list(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String s : yaml.getStringList(key)) out.add(MM.deserialize(s, r));
        return out;
    }

    /** Prefixed message to a sender. */
    public void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(MM.deserialize(raw("prefix")).append(get(key, r)));
    }
}
