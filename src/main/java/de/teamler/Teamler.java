package de.teamler;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class Teamler extends JavaPlugin {
    Weapons weapons;
    BlackHole hole;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Items.init(this);
        weapons = new Weapons(this);
        hole = new BlackHole(this);
        getServer().getPluginManager().registerEvents(new Menu(), this);
        getServer().getPluginManager().registerEvents(weapons, this);
        getServer().getPluginManager().registerEvents(hole, this);
        getServer().getScheduler().runTaskTimer(this, () -> { weapons.tick(); hole.tick(); }, 1, 1);
    }

    @Override
    public void onDisable() {
        if (hole != null) hole.stop();
        if (weapons != null) weapons.stopAll();
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length > 0 && a[0].equalsIgnoreCase("stop")) {
            hole.stop();
            s.sendMessage("Schwarzes Loch gestoppt.");
        } else if (s instanceof Player p) {
            Menu.openMain(p);
        }
        return true;
    }
}
