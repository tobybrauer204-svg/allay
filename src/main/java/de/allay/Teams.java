package de.allay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Element = Team = LuckPerms-Gruppe mit dem Recht allay.element.<name>. */
public class Teams implements TabExecutor {
    private final AllayPlugin plugin;
    Teams(AllayPlugin plugin) { this.plugin = plugin; }

    static String recht(String element) { return "allay.element." + element; }

    boolean darf(Player p, String element) { return p.hasPermission(recht(element)); }

    String team(Player p) {
        return Klassen.NAMES.stream().filter(k -> darf(p, k)).findFirst().orElse(null);
    }

    private boolean luckPerms() { return Bukkit.getPluginManager().getPlugin("LuckPerms") != null; }

    private void lp(String befehl) { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp " + befehl); }

    String einrichten() {
        if (!luckPerms()) return "LuckPerms ist nicht installiert.";
        for (String k : Klassen.NAMES) {
            lp("creategroup " + k);
            lp("group " + k + " permission set " + recht(k) + " true");
        }
        return "6 Teams in LuckPerms angelegt.";
    }

    String setzen(OfflinePlayer ziel, String element) {
        if (!luckPerms()) return "LuckPerms ist nicht installiert.";
        for (String k : Klassen.NAMES)
            if (!k.equals(element)) lp("user " + ziel.getUniqueId() + " parent remove " + k);
        lp("user " + ziel.getUniqueId() + " parent add " + element);
        // Altes Artefakt gehört zum alten Team
        plugin.data.set("klasse." + ziel.getUniqueId(), null);
        plugin.save();
        if (ziel.getPlayer() != null) {
            Player p = ziel.getPlayer();
            for (ItemStack s : p.getInventory().getContents()) {
                if (s == null || !s.hasItemMeta()) continue;
                String id = s.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING);
                if (id != null && id.startsWith("klasse:") && !id.equals("klasse:" + element)) s.setAmount(0);
            }
            Effekte.wolke(p.getLocation(), Particle.TOTEM_OF_UNDYING, 60);
            p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            p.sendMessage(Msg.p(Component.text("Du bist jetzt im Team " + element.toUpperCase(), NamedTextColor.GOLD)));
        }
        return ziel.getName() + " ist jetzt im Team " + element + ".";
    }

    // Alle Online-Spieler ohne Team gleichmäßig verteilen
    String verteilen() {
        if (!luckPerms()) return "LuckPerms ist nicht installiert.";
        List<Player> ohne = new ArrayList<>(Bukkit.getOnlinePlayers().stream().filter(p -> team(p) == null).toList());
        Collections.shuffle(ohne);
        List<String> elemente = new ArrayList<>(Klassen.NAMES);
        Collections.shuffle(elemente);
        for (int i = 0; i < ohne.size(); i++) setzen(ohne.get(i), elemente.get(i % elemente.size()));
        return ohne.size() + " Spieler verteilt.";
    }

    // ---- Projektwoche ----

    void projektStarten() {
        if (plugin.data.contains("start")) return;
        plugin.data.set("start", System.currentTimeMillis());
        plugin.save();
    }

    void wocheBeenden() {
        plugin.data.set("start", 0L);
        plugin.save();
        pruefeReveal();
    }

    void wocheNeu() {
        plugin.data.set("start", System.currentTimeMillis());
        plugin.data.set("revealt", false);
        plugin.save();
    }

    private long restMillis(String key) {
        if (!plugin.data.contains("start")) return Long.MAX_VALUE;
        long ende = plugin.data.getLong("start") + plugin.getConfig().getInt(key, 7) * 86_400_000L;
        return Math.max(0, ende - System.currentTimeMillis());
    }

    boolean schattenVersteckt() { return restMillis("tage-bis-reveal") > 0; }

    void pruefeReveal() {
        if (schattenVersteckt() || plugin.data.getBoolean("revealt")) return;
        plugin.data.set("revealt", true);
        plugin.save();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(Component.text("SCHATTEN ENTHÜLLT", NamedTextColor.DARK_PURPLE),
                    Component.text("Sie stehen jetzt in der Tabliste")));
            Effekte.wolke(p.getLocation(), Particle.SQUID_INK, 40);
        }
        Effekte.alle(Sound.ENTITY_WITHER_SPAWN, 1f);
    }

    // ---- /team ----

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage(Msg.p("Nur im Spiel.")); return true; }
        String alt = team(p);
        if (a.length < 2 || !a[0].equalsIgnoreCase("wechseln")) {
            p.sendMessage(Msg.p("Dein Team: " + (alt == null ? "keins" : alt) + " | /team wechseln <element>"));
            return true;
        }
        String neu = a[1].toLowerCase();
        long rest = restMillis("tage-bis-teamwechsel");
        if (!Klassen.NAMES.contains(neu)) p.sendMessage(Msg.p("Teams: " + String.join(", ", Klassen.NAMES)));
        else if (alt == null) p.sendMessage(Msg.p("Du hast noch kein Team."));
        else if (alt.equals(neu)) p.sendMessage(Msg.p("Da bist du schon."));
        else if (plugin.data.getBoolean("gewechselt." + p.getUniqueId())) p.sendMessage(Msg.p("Du hast schon einmal gewechselt."));
        else if (rest == Long.MAX_VALUE) p.sendMessage(Msg.p("Das Projekt hat noch nicht begonnen."));
        else if (rest > 0) p.sendMessage(Msg.p("Wechseln geht erst in " + (rest / 86_400_000L) + " Tagen und "
                + (rest / 3_600_000L % 24) + " Stunden."));
        else if (a.length < 3 || !a[2].equalsIgnoreCase("ja"))
            p.sendMessage(Msg.p("Du kannst nur 1 Mal wechseln! Bestätigen: /team wechseln " + neu + " ja"));
        else if (!luckPerms()) p.sendMessage(Msg.p("LuckPerms fehlt, sag einem Admin Bescheid."));
        else {
            plugin.data.set("gewechselt." + p.getUniqueId(), true);
            setzen(p, neu);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> o = a.length == 1 ? List.of("wechseln")
                : a.length == 2 ? Klassen.NAMES : a.length == 3 ? List.of("ja") : List.of();
        return o.stream().filter(x -> x.startsWith(a[a.length - 1].toLowerCase())).toList();
    }
}
