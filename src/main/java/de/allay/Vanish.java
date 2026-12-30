package de.allay;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Komplett unsichtbar für alle außer Admins. */
public class Vanish implements Listener {
    private final AllayPlugin plugin;
    Vanish(AllayPlugin plugin) { this.plugin = plugin; }

    boolean aktiv(UUID id) { return plugin.data.getBoolean("vanish." + id); }

    private void anwenden(Player ziel) {
        boolean weg = aktiv(ziel.getUniqueId());
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(ziel)) continue;
            if (weg && !viewer.hasPermission("allay.admin")) viewer.hidePlayer(plugin, ziel);
            else viewer.showPlayer(plugin, ziel);
        }
        ziel.setCollidable(!weg);
        ziel.setSleepingIgnored(weg);
    }

    String umschalten(Player p) {
        boolean an = !aktiv(p.getUniqueId());
        plugin.data.set("vanish." + p.getUniqueId(), an ? true : null);
        plugin.save();
        anwenden(p);
        p.sendMessage(Msg.p(an ? "Du bist jetzt im Vanish." : "Du bist wieder sichtbar."));
        return p.getName() + (an ? ": Vanish an." : ": Vanish aus.");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (aktiv(p.getUniqueId())) e.joinMessage(null);
        anwenden(p);
        for (Player other : Bukkit.getOnlinePlayers())
            if (aktiv(other.getUniqueId()) && !other.equals(p) && !p.hasPermission("allay.admin"))
                p.hidePlayer(plugin, other);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        if (aktiv(e.getPlayer().getUniqueId())) e.quitMessage(null);
    }

    @EventHandler public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && aktiv(p.getUniqueId())) e.setCancelled(true);
    }
    @EventHandler public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && aktiv(p.getUniqueId())) e.setCancelled(true);
    }
    @EventHandler public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() instanceof Player p && aktiv(p.getUniqueId())) e.setCancelled(true);
    }
}
