package de.allay;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Team;

/** Versteckt Spieler aus der Tabliste; Getarnte bekommen zusätzlich den schwarzen Skin. */
public class Tarnung implements Listener {
    private final AllayPlugin plugin;
    private final Set<UUID> ausgeblendet = new HashSet<>();
    private final Map<UUID, ProfileProperty> original = new HashMap<>();
    Tarnung(AllayPlugin plugin) { this.plugin = plugin; }

    boolean getarnt(UUID id) { return plugin.data.getBoolean("tarnung." + id); }

    boolean versteckt(Player p) {
        return getarnt(p.getUniqueId()) || (plugin.teams.schattenVersteckt() && plugin.teams.darf(p, "schatten"));
    }

    // Läuft jede Sekunde: Tabliste für alle abgleichen
    void tick() {
        plugin.teams.pruefeReveal();
        for (Player ziel : Bukkit.getOnlinePlayers()) {
            boolean weg = versteckt(ziel);
            if (!weg && !ausgeblendet.remove(ziel.getUniqueId())) continue;
            if (weg) ausgeblendet.add(ziel.getUniqueId());
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.canSee(ziel)) continue;
                if (weg && viewer.isListed(ziel)) viewer.unlistPlayer(ziel);
                else if (!weg && !viewer.isListed(ziel)) viewer.listPlayer(ziel);
            }
        }
    }

    String skinMerken(Player p) {
        for (ProfileProperty prop : p.getPlayerProfile().getProperties()) {
            if (!prop.getName().equals("textures") || prop.getSignature() == null) continue;
            plugin.data.set("tarnskin.value", prop.getValue());
            plugin.data.set("tarnskin.signature", prop.getSignature());
            plugin.save();
            return "Schwarzer Skin von " + p.getName() + " gespeichert.";
        }
        return "Bei " + p.getName() + " wurde kein signierter Skin gefunden.";
    }

    String setzen(Player p, boolean an) {
        plugin.data.set("tarnung." + p.getUniqueId(), an ? true : null);
        plugin.save();
        if (an) anziehen(p); else ausziehen(p);
        tick();
        Effekte.wolke(p.getLocation(), Particle.LARGE_SMOKE, 60);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        String hinweis = an && !plugin.data.contains("tarnskin.value")
                ? " Noch kein schwarzer Skin gespeichert: /allay skin <Name>" : "";
        return p.getName() + (an ? " ist jetzt versteckt." : " ist wieder sichtbar.") + hinweis;
    }

    private Team namensTeam() {
        var board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = board.getTeam("allay_tarn");
        if (t == null) t = board.registerNewTeam("allay_tarn");
        t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        return t;
    }

    // Namensschild nach der Einstellung für alle zeigen oder verstecken
    private void schild(Player p) {
        if (plugin.getConfig().getBoolean("namensschilder-verstecken", true) || getarnt(p.getUniqueId()))
            namensTeam().addEntry(p.getName());
        else namensTeam().removeEntry(p.getName());
    }

    void namen(boolean verstecken) {
        plugin.getConfig().set("namensschilder-verstecken", verstecken);
        plugin.saveConfig();
        Bukkit.getOnlinePlayers().forEach(this::schild);
    }

    private void anziehen(Player p) {
        namensTeam().addEntry(p.getName());
        String value = plugin.data.getString("tarnskin.value");
        if (value == null) return;
        PlayerProfile profile = p.getPlayerProfile();
        for (ProfileProperty prop : profile.getProperties())
            if (prop.getName().equals("textures")) original.putIfAbsent(p.getUniqueId(), prop);
        profile.setProperty(new ProfileProperty("textures", value, plugin.data.getString("tarnskin.signature")));
        p.setPlayerProfile(profile);
    }

    private void ausziehen(Player p) {
        schild(p);
        ProfileProperty alt = original.remove(p.getUniqueId());
        if (alt == null) return;
        PlayerProfile profile = p.getPlayerProfile();
        profile.setProperty(alt);
        p.setPlayerProfile(profile);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        e.joinMessage(versteckt(p) ? null : Msg.p(Msg.name(plugin, p).append(Component.text(" ist da."))));
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (getarnt(p.getUniqueId())) anziehen(p); else schild(p);
            tick();
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent e) {
        e.quitMessage(versteckt(e.getPlayer()) ? null : Msg.p(Msg.name(plugin, e.getPlayer()).append(Component.text(" ist weg."))));
        original.remove(e.getPlayer().getUniqueId());
        ausgeblendet.remove(e.getPlayer().getUniqueId());
    }
}
