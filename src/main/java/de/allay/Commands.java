package de.allay;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

public class Commands implements TabExecutor {
    private final AllayPlugin plugin;
    private final AltarEvent event;
    Commands(AllayPlugin plugin, AltarEvent event) { this.plugin = plugin; this.event = event; }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0) return false;
        String sub = a[0].toLowerCase();
        if (sub.equals("fortschritt")) {
            if (s instanceof Player p) s.sendMessage(Msg.p(plugin.klassen.progress(p)));
            return true;
        }
        if (!s.hasPermission("allay.admin")) { s.sendMessage(Msg.p("Dafür hast du keine Rechte.")); return true; }
        switch (sub) {
            case "altar" -> {
                if (s instanceof Player p) { event.build(p); s.sendMessage(Msg.p("Altar gebaut.")); }
                else s.sendMessage(Msg.p("Nur im Spiel."));
            }
            case "event" -> {
                if (a.length >= 2 && a[1].equalsIgnoreCase("stop")) {
                    event.stop();
                    s.sendMessage(Msg.p("Event gestoppt."));
                } else if (a.length >= 2 && a[1].equalsIgnoreCase("start")) {
                    String piece = a.length > 2 ? a[2].toLowerCase()
                            : AltarEvent.PIECES.get(ThreadLocalRandom.current().nextInt(AltarEvent.PIECES.size()));
                    int i = AltarEvent.PIECES.indexOf(piece);
                    if (i < 0) s.sendMessage(Msg.p("Teile: " + String.join(", ", AltarEvent.PIECES)));
                    else s.sendMessage(Msg.p(event.start(Gear.all(plugin).get(i))));
                } else return false;
            }
            case "team" -> {
                if (a.length == 2 && a[1].equalsIgnoreCase("setup")) s.sendMessage(Msg.p(plugin.teams.einrichten()));
                else if (a.length == 2 && a[1].equalsIgnoreCase("verteilen")) s.sendMessage(Msg.p(plugin.teams.verteilen()));
                else if (a.length == 4 && a[1].equalsIgnoreCase("set") && Klassen.NAMES.contains(a[3].toLowerCase())) {
                    var ziel = Bukkit.getOfflinePlayerIfCached(a[2]);
                    s.sendMessage(Msg.p(ziel == null ? "Spieler unbekannt." : plugin.teams.setzen(ziel, a[3].toLowerCase())));
                } else s.sendMessage(Msg.p("/allay team <setup|verteilen|set <Name> <element>>"));
            }
            case "verstecken", "zeigen" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                s.sendMessage(Msg.p(p == null ? "Spieler nicht online." : plugin.tarnung.setzen(p, sub.equals("verstecken"))));
            }
            case "skin" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                s.sendMessage(Msg.p(p == null ? "Spieler nicht online." : plugin.tarnung.skinMerken(p)));
            }
            case "woche" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("beenden")) { plugin.teams.wocheBeenden(); s.sendMessage(Msg.p("Woche 1 ist vorbei.")); }
                else if (a.length > 1 && a[1].equalsIgnoreCase("neu")) { plugin.teams.wocheNeu(); s.sendMessage(Msg.p("Woche 1 beginnt jetzt.")); }
                else s.sendMessage(Msg.p("/allay woche <neu|beenden>"));
            }
            case "menu", "menü" -> {
                if (s instanceof Player p) plugin.menu.start(p);
                else s.sendMessage(Msg.p("Nur im Spiel."));
            }
            case "vanish" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : s instanceof Player self ? self : null;
                if (p == null) s.sendMessage(Msg.p("Spieler nicht online."));
                else {
                    String antwort = plugin.vanish.umschalten(p);
                    if (!p.equals(s)) s.sendMessage(Msg.p(antwort));
                }
            }
            case "namen" -> {
                if (a.length > 1 && (a[1].equalsIgnoreCase("an") || a[1].equalsIgnoreCase("aus"))) {
                    plugin.tarnung.namen(a[1].equalsIgnoreCase("aus"));
                    s.sendMessage(Msg.p("Namensschilder sind " + a[1].toLowerCase() + "."));
                } else s.sendMessage(Msg.p("/allay namen <an|aus>"));
            }
            case "ansage" -> {
                if (a.length < 2) s.sendMessage(Msg.p("/allay ansage <Text>"));
                else {
                    Msg.alle(String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length)), net.kyori.adventure.text.format.NamedTextColor.WHITE);
                    Effekte.alle(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 1f);
                }
            }
            case "ritual" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("bauen") && s instanceof Player p) {
                    plugin.ritual.bauen(p.getLocation());
                    s.sendMessage(Msg.p("Ritual-Altar gebaut."));
                } else if (a.length > 1 && a[1].equalsIgnoreCase("abbrechen")) {
                    plugin.ritual.abbrechen();
                    s.sendMessage(Msg.p("Ritual abgebrochen, Artefakte liegen neben dem Altar."));
                } else s.sendMessage(Msg.p("/allay ritual <bauen|abbrechen>"));
            }
            case "projektstart" -> {
                plugin.teams.projektStarten();
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : s instanceof Player self ? self : null;
                if (p == null) { s.sendMessage(Msg.p("Spieler nicht online.")); return true; }
                p.getInventory().addItem(plugin.heartBlock.block()).values()
                        .forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
            }
            case "pickaxe" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : s instanceof Player self ? self : null;
                if (p == null) { s.sendMessage(Msg.p("Spieler nicht online.")); return true; }
                p.getInventory().addItem(plugin.heartBlock.pickaxe()).values()
                        .forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
            }
            case "charakter" -> {
                String k = a.length > 1 ? a[1].toLowerCase() : "zufall";
                if (k.equals("zufall")) k = Klassen.NAMES.get(ThreadLocalRandom.current().nextInt(Klassen.NAMES.size()));
                Player p = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : s instanceof Player self ? self : null;
                if (p == null || !Klassen.NAMES.contains(k))
                    s.sendMessage(Msg.p("/allay charakter <zufall|" + String.join("|", Klassen.NAMES) + "> [Name]"));
                else plugin.klassen.paper(p, k);
            }
            case "finale" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("start")) s.sendMessage(Msg.p(plugin.finale.start()));
                else if (a.length > 1 && a[1].equalsIgnoreCase("stop")) { plugin.finale.stop(); s.sendMessage(Msg.p("Finale gestoppt.")); }
                else return false;
            }
            case "give" -> {
                Player p = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (p == null) { s.sendMessage(Msg.p("Spieler nicht online.")); return true; }
                var items = Gear.all(plugin);
                for (int i = 0; i < items.size(); i++)
                    if (a.length < 3 || a[2].equalsIgnoreCase(AltarEvent.PIECES.get(i)))
                        p.getInventory().addItem(items.get(i)).values()
                                .forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
            }
            case "revive" -> {
                var target = a.length > 1 ? Bukkit.getOfflinePlayerIfCached(a[1]) : null;
                if (target == null) { s.sendMessage(Msg.p("Spieler unbekannt.")); return true; }
                plugin.setState(target.getUniqueId(), null);
                s.sendMessage(Msg.p(a[1] + " ist wieder frei."));
            }
            case "status" -> {
                var section = plugin.data.getConfigurationSection("state");
                if (section == null || section.getKeys(false).isEmpty()) s.sendMessage(Msg.p("Niemand ist tot."));
                else for (String id : section.getKeys(false))
                    s.sendMessage(Msg.p(Bukkit.getOfflinePlayer(UUID.fromString(id)).getName() + ": " + section.getString(id)));
            }
            case "macereset" -> {
                plugin.data.set("mace", false);
                plugin.save();
                s.sendMessage(Msg.p("Die Mace kann wieder einmal per Ritual entstehen."));
            }
            default -> { return false; }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> options = null;
        if (a.length == 1) options = List.of("altar", "event", "give", "revive", "status", "macereset", "projektstart", "pickaxe", "charakter", "finale", "fortschritt", "team", "verstecken", "zeigen", "skin", "woche", "menu", "vanish", "namen", "ansage", "ritual");
        if (!s.hasPermission("allay.admin")) options = a.length == 1 ? List.of("fortschritt") : List.of();
        else if (a.length == 2 && (a[0].equalsIgnoreCase("event") || a[0].equalsIgnoreCase("finale"))) options = List.of("start", "stop");
        else if (a.length == 3 && (a[0].equalsIgnoreCase("event") || a[0].equalsIgnoreCase("give"))) options = AltarEvent.PIECES;
        if (s.hasPermission("allay.admin") && a.length == 2 && a[0].equalsIgnoreCase("charakter")) options = Klassen.NAMES;
        if (a.length == 3 && a[0].equalsIgnoreCase("charakter")) return null;
        if (s.hasPermission("allay.admin") && a[0].equalsIgnoreCase("team")) {
            if (a.length == 2) options = List.of("setup", "verteilen", "set");
            if (a.length == 3) return null;
            if (a.length == 4) options = Klassen.NAMES;
        }
        if (s.hasPermission("allay.admin") && a.length == 2 && a[0].equalsIgnoreCase("woche")) options = List.of("neu", "beenden");
        if (s.hasPermission("allay.admin") && a.length == 2 && a[0].equalsIgnoreCase("ritual")) options = List.of("bauen", "abbrechen");
        if (s.hasPermission("allay.admin") && a.length == 2 && a[0].equalsIgnoreCase("namen")) options = List.of("an", "aus");
        if (options == null) return null;
        return options.stream().filter(o -> o.startsWith(a[a.length - 1].toLowerCase())).toList();
    }
}
