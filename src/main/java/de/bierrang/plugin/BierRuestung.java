package de.bierrang.plugin;

import org.bukkit.plugin.java.JavaPlugin;

public class BierRuestung extends JavaPlugin {

    private static BierRuestung instance;
    private ArmorManager armorManager;
    private ArmorGUI armorGUI;
    private ArmorListener armorListener;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        armorManager = new ArmorManager(this);
        armorGUI = new ArmorGUI(this);
        armorListener = new ArmorListener(this);

        getCommand("armorGUI").setExecutor(new ArmorGUICommand(this));
        getCommand("beaconbook").setExecutor(new BookCommand(this));

        getServer().getPluginManager().registerEvents(armorListener, this);
        getServer().getPluginManager().registerEvents(armorGUI, this);

        RecipeManager.registerRecipes(this);
        getServer().getOnlinePlayers().forEach(armorListener::refresh);

        getLogger().info("BierRuestung v" + getPluginMeta().getVersion() + " geladen!");
    }

    @Override
    public void onDisable() {
        if (armorListener != null) {
            getServer().getOnlinePlayers().forEach(armorListener::removeBonuses);
        }
    }

    public static BierRuestung getInstance() { return instance; }
    public ArmorManager getArmorManager() { return armorManager; }
    public ArmorGUI getArmorGUI() { return armorGUI; }
}
