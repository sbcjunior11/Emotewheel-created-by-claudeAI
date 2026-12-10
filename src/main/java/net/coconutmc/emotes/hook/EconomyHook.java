package net.coconutmc.emotes.hook;

import net.coconutmc.emotes.CoconutEmotes;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.lang.reflect.Method;
import java.util.Locale;

/** Vault economy through reflection – no compile-time dependency on VaultAPI. */
public final class EconomyHook {
    private final CoconutEmotes plugin;
    private Object economy;
    private Method has, withdraw, format, success;

    public EconomyHook(CoconutEmotes plugin) { this.plugin = plugin; }

    public void setup() {
        economy = null;
        if (!plugin.settings().useVault || Bukkit.getPluginManager().getPlugin("Vault") == null) return;
        try {
            Class<?> eco = Class.forName("net.milkbowl.vault.economy.Economy");
            economy = provider(eco);
            if (economy == null) return;
            has = eco.getMethod("has", OfflinePlayer.class, double.class);
            withdraw = eco.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            format = eco.getMethod("format", double.class);
            success = Class.forName("net.milkbowl.vault.economy.EconomyResponse").getMethod("transactionSuccess");
            plugin.getLogger().info("Vault economy hooked.");
        } catch (Exception e) {
            economy = null;
            plugin.getLogger().warning("Vault found but its economy could not be hooked: " + e.getMessage());
        }
    }

    private static <T> Object provider(Class<T> c) {
        var reg = Bukkit.getServicesManager().getRegistration(c);
        return reg == null ? null : reg.getProvider();
    }

    public boolean available() { return economy != null; }

    public boolean has(OfflinePlayer p, double amount) {
        try { return (boolean) has.invoke(economy, p, amount); } catch (Exception e) { return false; }
    }

    public boolean withdraw(OfflinePlayer p, double amount) {
        try { return (boolean) success.invoke(withdraw.invoke(economy, p, amount)); } catch (Exception e) { return false; }
    }

    public String format(double amount) {
        if (economy != null) {
            try { return String.valueOf(format.invoke(economy, amount)); } catch (Exception ignored) { }
        }
        return String.format(Locale.ROOT, "%,.0f", amount);
    }
}
