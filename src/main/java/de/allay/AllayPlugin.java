package de.allay;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AllayPlugin extends JavaPlugin {
    NamespacedKey headKey, gearKey;
    private File file;
    private AltarEvent altarEvent;
    YamlConfiguration data;
    Finale finale;
    HeartBlock heartBlock;
    Klassen klassen;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        headKey = new NamespacedKey(this, "head_owner");
        gearKey = new NamespacedKey(this, "gear");
        file = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(file);
        var pm = getServer().getPluginManager();
        pm.registerEvents(new HeadListener(this), this);
        pm.registerEvents(new CombatListener(this), this);
        Gear gear = new Gear(this);
        pm.registerEvents(gear, this);
        altarEvent = new AltarEvent(this);
        pm.registerEvents(altarEvent, this);
        finale = new Finale(this);
        heartBlock = new HeartBlock(this);
        klassen = new Klassen(this);
        pm.registerEvents(heartBlock, this);
        pm.registerEvents(klassen, this);
        var commands = new Commands(this, altarEvent);
        getCommand("allay").setExecutor(commands);
        getCommand("allay").setTabCompleter(commands);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                gear.tick(p);
                p.sendActionBar(heart());
            }
        }, 20L, 20L);
    }

    Component heart() {
        if (getConfig().getBoolean("resourcepack-herz"))
            return Component.text("\uE000").font(Key.key("allay", "hud")).color(NamedTextColor.WHITE);
        return Component.text("❤", NamedTextColor.AQUA);
    }

    // Status: null = lebt, DEAD = wiederbelebbar, PERMA = für immer gebannt
    String state(UUID id) { return data.getString("state." + id); }

    void setState(UUID id, String state) {
        data.set("state." + id, state);
        save();
    }

    void save() {
        try { data.save(file); }
        catch (IOException e) { getLogger().severe("data.yml nicht gespeichert: " + e.getMessage()); }
    }

    @Override
    public void onDisable() {
        if (altarEvent != null) altarEvent.stop();
        if (finale != null) finale.stop();
    }
}
