package de.allay;

import org.bukkit.*;
import org.bukkit.entity.Player;

/** Alle Sounds und Partikel an einer Stelle. */
final class Effekte {
    private Effekte() {}

    static void alle(Sound sound, float pitch) {
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, sound, 1f, pitch);
    }

    static void wolke(Location at, Particle particle, int anzahl) {
        at.getWorld().spawnParticle(particle, at.clone().add(0, 1, 0), anzahl, 0.5, 0.8, 0.5, 0.05);
    }

    static void ring(Location at, Particle particle, double radius) {
        for (int i = 0; i < 32; i++) {
            double w = Math.PI * 2 * i / 32;
            at.getWorld().spawnParticle(particle, at.clone().add(Math.cos(w) * radius, 0.2, Math.sin(w) * radius), 1, 0, 0, 0, 0);
        }
    }
}
