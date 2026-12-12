package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

public final class EconomyHook {

    private final VortexTimePlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private VaultBridge vault;
    private boolean dirty;

    public EconomyHook(VortexTimePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "balances.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    private VaultBridge vault() {
        if (vault != null) {
            return vault;
        }
        Plugin vaultPlugin = Bukkit.getPluginManager().getPlugin("Vault");
        if (vaultPlugin == null || !vaultPlugin.isEnabled()) {
            return null;
        }
        try {
            vault = VaultBridge.create();
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Vault economy is not available, using internal balance", t);
            vault = null;
        }
        return vault;
    }

    public boolean isVault() {
        return vault() != null;
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        VaultBridge bridge = vault();
        if (bridge != null) {
            try {
                return bridge.deposit(player, amount);
            } catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "Vault deposit failed", t);
                return false;
            }
        }
        String path = "balances." + player.getUniqueId();
        data.set(path, data.getDouble(path, 0.0) + amount);
        dirty = true;
        return true;
    }

    public double getBalance(OfflinePlayer player) {
        VaultBridge bridge = vault();
        if (bridge != null) {
            try {
                return bridge.balance(player);
            } catch (Throwable t) {
                return 0.0;
            }
        }
        return data.getDouble("balances." + player.getUniqueId(), 0.0);
    }

    public String format(double amount) {
        VaultBridge bridge = vault();
        if (bridge != null) {
            try {
                return bridge.format(amount);
            } catch (Throwable t) {
                return Util.money(amount);
            }
        }
        return Util.money(amount);
    }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public void save() {
        try {
            plugin.getDataFolder().mkdirs();
            data.save(file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save balances.yml", ex);
        }
    }
}
