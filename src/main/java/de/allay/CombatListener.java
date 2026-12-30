package de.allay;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class CombatListener implements Listener {
    private final AllayPlugin plugin;
    private final Map<UUID, Long> until = new HashMap<>();
    CombatListener(AllayPlugin plugin) { this.plugin = plugin; }

    long millisLeft(Player p) {
        return Math.max(0, until.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis());
    }

    private boolean inCombat(Player p) {
        return until.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    private void tag(Player p) {
        if (!inCombat(p)) p.sendMessage(Msg.p(Component.text("Du bist im Kampf! Nicht ausloggen.", NamedTextColor.RED)));
        until.put(p.getUniqueId(), System.currentTimeMillis() + plugin.getConfig().getInt("combat-sekunden") * 1000L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Object source = e.getDamager() instanceof Projectile pr ? pr.getShooter() : e.getDamager();
        if (source instanceof Player attacker && !attacker.equals(victim)) {
            tag(victim);
            tag(attacker);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        var r = e.getReason();
        if (inCombat(e.getPlayer()) && (r == PlayerQuitEvent.QuitReason.DISCONNECTED || r == PlayerQuitEvent.QuitReason.TIMED_OUT))
            e.getPlayer().setHealth(0);
        until.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler public void onDeath(PlayerDeathEvent e) { until.remove(e.getEntity().getUniqueId()); }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!inCombat(e.getPlayer())) return;
        String cmd = e.getMessage().substring(1).split(" ")[0].toLowerCase();
        cmd = cmd.substring(cmd.indexOf(':') + 1);
        if (plugin.getConfig().getStringList("blockierte-befehle-im-kampf").contains(cmd)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Msg.p(Component.text("Im Kampf gesperrt.", NamedTextColor.RED)));
        }
    }
}
