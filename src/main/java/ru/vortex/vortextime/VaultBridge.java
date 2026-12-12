package ru.vortex.vortextime;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

final class VaultBridge {

    private final Economy economy;

    private VaultBridge(Economy economy) {
        this.economy = economy;
    }

    static VaultBridge create() {
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null || rsp.getProvider() == null) {
            return null;
        }
        return new VaultBridge(rsp.getProvider());
    }

    boolean deposit(OfflinePlayer player, double amount) {
        EconomyResponse response = economy.depositPlayer(player, amount);
        return response != null && response.transactionSuccess();
    }

    double balance(OfflinePlayer player) {
        return economy.getBalance(player);
    }

    String format(double amount) {
        return economy.format(amount);
    }
}
