package ru.vortex.vortextime;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class VortexTimePlugin extends JavaPlugin {

    private static VortexTimePlugin instance;

    private EconomyHook economy;
    private RegionManager regions;
    private TalismanManager talismans;
    private AirdropManager airdrops;
    private BuyerShop buyer;

    public static VortexTimePlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        setupConfig();

        economy = new EconomyHook(this);
        regions = new RegionManager(this);
        regions.load();
        talismans = new TalismanManager(this);
        airdrops = new AirdropManager(this);
        buyer = new BuyerShop(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new ProtectionListener(this), this);
        pm.registerEvents(talismans, this);
        pm.registerEvents(airdrops, this);
        pm.registerEvents(buyer, this);

        VortexCommand vortexCommand = new VortexCommand(this);
        register("vortex", vortexCommand, vortexCommand);
        BuyerCommand buyerCommand = new BuyerCommand(this);
        register("buyer", buyerCommand, buyerCommand);
        MysticCommand mysticCommand = new MysticCommand(this);
        register("mystic", mysticCommand, mysticCommand);
        TalismanCommand talismanCommand = new TalismanCommand(this);
        register("talisman", talismanCommand, talismanCommand);

        talismans.start();
        airdrops.start();

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            regions.saveIfDirty();
            economy.saveIfDirty();
        }, 600L, 600L);

        Bukkit.getConsoleSender().sendMessage(Util.PREFIX + Util.color("&aПлагин включён. Регионов загружено: &f" + regions.size()
                + " &7| Экономика: &f" + (economy.isVault() ? "Vault" : "внутренний баланс")));
    }

    @Override
    public void onDisable() {
        if (talismans != null) {
            talismans.shutdown();
        }
        if (airdrops != null) {
            airdrops.shutdown();
        }
        if (regions != null) {
            regions.save();
        }
        if (economy != null) {
            economy.save();
        }
        Bukkit.getScheduler().cancelTasks(this);
    }

    private void register(String name, org.bukkit.command.CommandExecutor executor, org.bukkit.command.TabCompleter completer) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().severe("Command /" + name + " is missing in plugin.yml");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(completer);
    }

    private void setupConfig() {
        FileConfiguration c = getConfig();
        c.addDefault("airdrop.interval-minutes", 30);
        c.addDefault("airdrop.range", 1500);
        c.addDefault("airdrop.unlock-seconds", 60);
        c.addDefault("airdrop.despawn-minutes", 10);
        c.addDefault("airdrop.world", "");
        c.addDefault("buyer.prices.ROTTEN_FLESH", 2.0);
        c.addDefault("buyer.prices.BONE", 3.0);
        c.addDefault("buyer.prices.GUNPOWDER", 8.0);
        c.addDefault("buyer.prices.BLAZE_ROD", 25.0);
        c.addDefault("buyer.prices.ENDER_PEARL", 30.0);
        c.addDefault("buyer.prices.DIAMOND", 150.0);
        c.addDefault("buyer.prices.NETHERITE_SCRAP", 500.0);
        c.options().copyDefaults(true);
        saveConfig();
    }

    public EconomyHook getEconomy() {
        return economy;
    }

    public RegionManager getRegions() {
        return regions;
    }

    public TalismanManager getTalismans() {
        return talismans;
    }

    public AirdropManager getAirdrops() {
        return airdrops;
    }

    public BuyerShop getBuyer() {
        return buyer;
    }
}
