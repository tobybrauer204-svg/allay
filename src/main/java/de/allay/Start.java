package de.allay;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/** /start: Countdown, Teams an ihre Startpunkte, Worldborder aus, 1 Artefakt pro Team. */
public class Start implements TabExecutor {
    private final AllayPlugin plugin;
    private BukkitTask countdown;
    Start(AllayPlugin plugin) { this.plugin = plugin; }

    // "luft" ist dasselbe Team wie "wind"
    private static String team(String eingabe) {
        String t = eingabe.toLowerCase();
        return t.equals("luft") ? "wind" : t;
    }

    private static String titel(String team) { return team.equals("wind") ? "LUFT" : team.toUpperCase(); }

    private Location punkt(String team) { return plugin.data.getLocation("startpunkt." + team); }

    private List<Player> mitglieder(String team) {
        return new ArrayList<>(Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.getGameMode() != GameMode.SPECTATOR && !plugin.vanish.aktiv(p.getUniqueId()))
                .filter(p -> team.equals(plugin.teams.team(p)))
                .toList());
    }

    private void sag(CommandSender s, String text) { s.sendMessage(Msg.p(text)); }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("allay.admin")) { sag(s, "Dafür hast du keine Rechte."); return true; }
        if (a.length == 0) { starten(s); return true; }
        switch (a[0].toLowerCase()) {
            case "position" -> position(s, a);
            case "liste" -> {
                for (String t : Klassen.NAMES) {
                    Location l = punkt(t);
                    sag(s, titel(t) + ": " + (l == null || l.getWorld() == null ? "nicht gesetzt"
                            : l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + " (" + l.getWorld().getName() + ")")
                            + " | " + mitglieder(t).size() + " online");
                }
            }
            case "abbrechen" -> {
                if (countdown == null) sag(s, "Es läuft kein Countdown.");
                else {
                    countdown.cancel();
                    countdown = null;
                    Msg.alle("Der Start wurde abgebrochen.", NamedTextColor.RED);
                }
            }
            case "reset" -> {
                plugin.data.set("gestartet", null);
                plugin.save();
                sag(s, "Du kannst /start wieder benutzen.");
            }
            default -> sag(s, "/start | /start position <team> [x y z] | /start liste | /start abbrechen | /start reset");
        }
        return true;
    }

    private void position(CommandSender s, String[] a) {
        if ((a.length != 2 && a.length != 5) || !Klassen.NAMES.contains(team(a[1]))) {
            sag(s, "/start position <blitz|feuer|eis|luft|schatten|natur> [x y z]");
            return;
        }
        Location l;
        World welt = s instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
        if (a.length == 5) {
            try {
                // Komma als Dezimaltrennzeichen geht auch
                double x = Double.parseDouble(a[2].replace(',', '.'));
                double y = Double.parseDouble(a[3].replace(',', '.'));
                double z = Double.parseDouble(a[4].replace(',', '.'));
                l = new Location(welt, x, y, z);
                // ganze Zahlen auf die Blockmitte setzen
                if (x == Math.floor(x)) l.add(0.5, 0, 0);
                if (z == Math.floor(z)) l.add(0, 0, 0.5);
            } catch (NumberFormatException e) {
                sag(s, "Die Koordinaten müssen Zahlen sein.");
                return;
            }
        } else if (s instanceof Player p) l = p.getLocation();
        else { sag(s, "Von der Konsole bitte x y z angeben."); return; }
        plugin.data.set("startpunkt." + team(a[1]), l);
        plugin.save();
        sag(s, "Startpunkt für " + titel(team(a[1])) + " gesetzt: "
                + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ());
    }

    private void starten(CommandSender s) {
        if (countdown != null) { sag(s, "Der Countdown läuft schon."); return; }
        if (plugin.data.getBoolean("gestartet")) { sag(s, "Das Projekt läuft schon. Neu starten: /start reset"); return; }
        if (plugin.finale.running()) { sag(s, "Das Finale läuft gerade."); return; }
        List<String> fehlt = Klassen.NAMES.stream()
                .filter(t -> !mitglieder(t).isEmpty() && (punkt(t) == null || punkt(t).getWorld() == null)).toList();
        if (!fehlt.isEmpty()) {
            sag(s, "Startpunkt fehlt für: " + String.join(", ", fehlt.stream().map(Start::titel).toList()));
            return;
        }
        if (Klassen.NAMES.stream().allMatch(t -> mitglieder(t).isEmpty())) {
            sag(s, "Kein Spieler hat ein Team. Erst: /allay team verteilen");
            return;
        }
        List<String> ohne = Bukkit.getOnlinePlayers().stream()
                .filter(p -> plugin.teams.team(p) == null).map(Player::getName).toList();
        if (!ohne.isEmpty()) sag(s, "Achtung, ohne Team (werden nicht teleportiert): " + String.join(", ", ohne));

        int[] rest = {Math.max(1, plugin.getConfig().getInt("start-countdown-sekunden", 10))};
        Msg.alle("Das Projekt startet in " + rest[0] + " Sekunden!", NamedTextColor.GOLD);
        countdown = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (rest[0] > 0) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.showTitle(Title.title(Component.text(rest[0], NamedTextColor.AQUA), Component.text("Allay SMP")));
                    p.playSound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, rest[0] <= 3 ? 2f : 1f);
                }
                rest[0]--;
                return;
            }
            countdown.cancel();
            countdown = null;
            los();
        }, 0L, 20L);
    }

    private void los() {
        for (World w : Bukkit.getWorlds()) w.getWorldBorder().reset();
        for (String t : Klassen.NAMES) {
            List<Player> team = mitglieder(t);
            Location ziel = punkt(t);
            if (team.isEmpty() || ziel == null || ziel.getWorld() == null) continue;
            for (Player p : team) {
                p.teleport(ziel);
                p.setFallDistance(0);
                Effekte.wolke(ziel, Particle.TOTEM_OF_UNDYING, 60);
            }
            // nur 1 zufälliger Spieler pro Team bekommt das Artefakt
            Player glueck = team.get(ThreadLocalRandom.current().nextInt(team.size()));
            plugin.klassen.paper(glueck, t);
            for (Player p : team)
                p.sendMessage(Msg.p(glueck.getName() + " trägt das Artefakt eures Teams " + titel(t) + "."));
        }
        plugin.teams.wocheNeu();
        plugin.data.set("gestartet", true);
        plugin.save();
        for (Player p : Bukkit.getOnlinePlayers())
            p.showTitle(Title.title(Component.text("LOS!", NamedTextColor.GOLD), Component.text("Die Border ist weg")));
        Effekte.alle(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        Msg.alle("Das Projekt ist gestartet!", NamedTextColor.GREEN);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("allay.admin")) return List.of();
        List<String> o = List.of();
        if (a.length == 1) o = List.of("position", "liste", "abbrechen", "reset");
        else if (a.length == 2 && a[0].equalsIgnoreCase("position"))
            o = List.of("blitz", "feuer", "eis", "luft", "schatten", "natur");
        return o.stream().filter(x -> x.startsWith(a[a.length - 1].toLowerCase())).toList();
    }
}
