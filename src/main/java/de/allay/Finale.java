package de.allay;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public class Finale {
    private final AllayPlugin plugin;
    private final List<Player> players = new ArrayList<>();
    private BukkitTask task;
    private World world;
    private Location oldCenter;
    private double oldSize;
    private int time;
    Finale(AllayPlugin plugin) { this.plugin = plugin; }

    boolean running() { return task != null; }

    String start() {
        if (running()) return "Das Finale läuft schon.";
        Location center = plugin.data.getLocation("altar");
        if (center == null) return "Erst einen Altar bauen: /allay altar";
        players.clear();
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getGameMode() == GameMode.SURVIVAL && p.getWorld().equals(center.getWorld())) players.add(p);
        if (players.size() < 2) return "Mindestens 2 Spieler im Survival nötig.";
        world = center.getWorld();
        WorldBorder b = world.getWorldBorder();
        oldCenter = b.getCenter();
        oldSize = b.getSize();
        b.setCenter(center);
        b.setSize(200);
        time = -10;
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(center), 0L, 20L);
        return "Finale gestartet. Spieler außerhalb des Kreises (200x200) nehmen Schaden!";
    }

    private void title(String big, String small, NamedTextColor color) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(Component.text(big, color), Component.text(small)));
            p.playSound(p, Sound.BLOCK_BELL_USE, 1f, 1f);
        }
    }

    private void tick(Location center) {
        if (time < 0) {
            title(String.valueOf(-time), "Das Allay-Finale beginnt", NamedTextColor.AQUA);
            time++;
            return;
        }
        if (time == 0) {
            title("FINALE!", "Nur einer überlebt", NamedTextColor.RED);
            world.getWorldBorder().setSize(20, 600);
        }
        List<Player> alive = players.stream().filter(p -> plugin.state(p.getUniqueId()) == null).toList();
        if (alive.size() <= 1) {
            String winner = alive.isEmpty() ? "Niemand" : alive.get(0).getName();
            title(winner, "gewinnt das Allay-Finale!", NamedTextColor.GOLD);
            stop();
            return;
        }
        if (time > 0 && time % 60 == 0) {
            title(alive.size() + " übrig", "Alle leuchten 10 Sekunden", NamedTextColor.YELLOW);
            alive.forEach(p -> p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 200, 0)));
        }
        if (time % 8 == 0) {
            double r = world.getWorldBorder().getSize() / 2;
            var rnd = ThreadLocalRandom.current();
            Location l = center.clone().add(rnd.nextDouble(-r, r), 0, rnd.nextDouble(-r, r));
            world.strikeLightningEffect(world.getHighestBlockAt(l).getLocation());
        }
        time++;
    }

    void stop() {
        if (!running()) return;
        task.cancel();
        task = null;
        world.getWorldBorder().setCenter(oldCenter);
        world.getWorldBorder().setSize(oldSize);
    }
}
