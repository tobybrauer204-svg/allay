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
    Teams teams;
    Tarnung tarnung;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        headKey = new NamespacedKey(this, "head_owner");
        gearKey = new NamespacedKey(this, "gear");
        file = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(file);
        var pm = getServer().getPluginManager();
        pm.registerEvents(new HeadListener(this), this);
        CombatListener combat = new CombatListener(this);
        pm.registerEvents(combat, this);
        Gear gear = new Gear(this);
        pm.registerEvents(gear, this);
        altarEvent = new AltarEvent(this);
        pm.registerEvents(altarEvent, this);
        finale = new Finale(this);
        heartBlock = new HeartBlock(this);
        klassen = new Klassen(this);
        pm.registerEvents(heartBlock, this);
        pm.registerEvents(klassen, this);
        teams = new Teams(this);
        tarnung = new Tarnung(this);
        pm.registerEvents(tarnung, this);
        getCommand("team").setExecutor(teams);
        getCommand("team").setTabCompleter(teams);
        Bukkit.getScheduler().runTaskTimer(this, tarnung::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, heartBlock::partikel, 20L, 10L);
        var commands = new Commands(this, altarEvent);
        getCommand("allay").setExecutor(commands);
        getCommand("allay").setTabCompleter(commands);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                gear.tick(p);
            }
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) p.sendActionBar(hud(combat.millisLeft(p)));
        }, 5L, 5L);
    }

    // Herz, und im Kampf darueber der Countdown
    Component hud(long millis) {
        boolean pack = getConfig().getBoolean("resourcepack-herz");
        if (!pack) {
            Component heart = Component.text("\u2764", NamedTextColor.AQUA);
            return millis > 0 ? heart.append(Component.text(" " + (millis / 1000 + 1) + "s", NamedTextColor.RED)) : heart;
        }
        String text = "\uE000";
        if (millis > 0) {
            double total = Math.max(1, getConfig().getInt("combat-sekunden", 15)) * 1000.0;
            int step = (int) Math.min(10, Math.ceil(millis / total * 10));
            text = String.valueOf((char) (0xE001 + step)) + "\uF801\uE000\uF802";
        }
        // ohne Schatten, damit die Pixel sauber bleiben
        return Component.text(text).font(Key.key("allay", "hud")).color(NamedTextColor.WHITE)
                .shadowColor(net.kyori.adventure.text.format.ShadowColor.none());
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
