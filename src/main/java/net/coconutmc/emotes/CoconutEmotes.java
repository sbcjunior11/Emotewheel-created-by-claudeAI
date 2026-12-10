package net.coconutmc.emotes;

import net.coconutmc.emotes.anim.EmoteManager;
import net.coconutmc.emotes.command.EmoteCommand;
import net.coconutmc.emotes.data.Storage;
import net.coconutmc.emotes.gui.CollectionMenu;
import net.coconutmc.emotes.gui.Icons;
import net.coconutmc.emotes.gui.MenuListener;
import net.coconutmc.emotes.gui.WheelMenu;
import net.coconutmc.emotes.hook.EconomyHook;
import net.coconutmc.emotes.listener.CombatTracker;
import net.coconutmc.emotes.listener.PlayerListener;
import net.coconutmc.emotes.net.ClientChannel;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.logging.Level;

/**
 * CoconutMC Emote Wheel – Tropical Soul. Futuristic Style. Unlimited Vibes.
 */
public final class CoconutEmotes extends JavaPlugin {
    private Settings settings;
    private Messages messages;
    private EmoteRegistry registry;
    private Storage storage;
    private EconomyHook economy;
    private EmoteService service;
    private EmoteManager manager;
    private Icons icons;
    private WheelMenu wheel;
    private CollectionMenu collection;
    private ClientChannel channel;
    private CombatTracker combat;
    private BukkitTask autosave;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        for (String f : new String[]{"emotes.yml", "messages.yml"})
            if (!new File(getDataFolder(), f).exists()) saveResource(f, false);

        settings = new Settings(getConfig());
        messages = new Messages(this); messages.load();
        registry = new EmoteRegistry(this); registry.load();
        storage = new Storage(this);
        try {
            storage.init();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Could not open the SQLite database - disabling CoconutEmotes.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        economy = new EconomyHook(this);
        combat = new CombatTracker(this);
        service = new EmoteService(this);
        manager = new EmoteManager(this);
        icons = new Icons(this);
        wheel = new WheelMenu(this);
        collection = new CollectionMenu(this);
        channel = new ClientChannel(this);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        EmoteCommand cmd = new EmoteCommand(this);
        PluginCommand pc = getCommand("emote");
        if (pc != null) { pc.setExecutor(cmd); pc.setTabCompleter(cmd); }
        channel.register();

        // Vault registers its economy service during its own enable; hook on the first tick
        getServer().getScheduler().runTask(this, () -> economy.setup());
        startAutosave();

        // players already online (e.g. after a plugin reload) get their data loaded
        for (Player p : getServer().getOnlinePlayers()) {
            storage.loadAsync(p, d -> { service.applyDefaults(p, d); channel.sync(p); });
        }
        getLogger().info("CoconutEmotes enabled - " + registry.size() + " emotes.");
    }

    @Override
    public void onDisable() {
        if (autosave != null) autosave.cancel();
        if (manager != null) manager.stopAll();          // removes every hologram entity
        if (channel != null) channel.unregister();
        if (storage != null) storage.close();            // flushes dirty data
    }

    private void startAutosave() {
        if (autosave != null) autosave.cancel();
        long ticks = settings.autosaveMinutes * 60L * 20L;
        autosave = getServer().getScheduler().runTaskTimer(this, () -> storage.flushDirty(), ticks, ticks);
    }

    /** /emote reload */
    public void reloadPlugin() {
        manager.stopAll();
        for (Player p : getServer().getOnlinePlayers()) {
            var holder = p.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof WheelMenu.Holder || holder instanceof CollectionMenu.Holder) p.closeInventory();
        }
        reloadConfig();
        settings = new Settings(getConfig());
        messages.load();
        registry.load();
        economy.setup();
        startAutosave();
        channel.unregister();
        channel.register();
        for (Player p : getServer().getOnlinePlayers()) channel.sync(p);
    }

    /** Opens the companion-mod wheel when the client has the mod, otherwise the chest-GUI wheel. */
    public void openWheel(Player p) {
        if (channel.has(p) && settings.companion) channel.sync(p, true);
        else wheel.open(p);
    }

    public Settings settings() { return settings; }
    public Messages messages() { return messages; }
    public EmoteRegistry registry() { return registry; }
    public Storage storage() { return storage; }
    public EconomyHook economy() { return economy; }
    public EmoteService service() { return service; }
    public EmoteManager manager() { return manager; }
    public Icons icons() { return icons; }
    public WheelMenu wheel() { return wheel; }
    public CollectionMenu collection() { return collection; }
    public ClientChannel channel() { return channel; }
    public CombatTracker combat() { return combat; }
}
