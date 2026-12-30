package de.allay;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Jede Meldung des Plugins beginnt mit "Allay | ". */
final class Msg {
    private Msg() {}

    private static final Component PREFIX = Component.text("Allay", NamedTextColor.BLUE, TextDecoration.BOLD)
            .append(Component.text(" | ", NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false));

    static Component p(Component text) {
        return Component.empty().append(PREFIX).append(text.colorIfAbsent(NamedTextColor.GRAY));
    }

    static Component p(String text) { return p(Component.text(text)); }

    // Name in Teamfarbe; wer versteckt ist, bleibt anonym
    static Component name(AllayPlugin plugin, Player p) {
        if (plugin.vanish.aktiv(p.getUniqueId()) || plugin.tarnung.versteckt(p))
            return Component.text("???", NamedTextColor.DARK_GRAY);
        String team = plugin.teams.team(p);
        NamedTextColor farbe = NamedTextColor.WHITE;
        for (Waffen.Element e : Waffen.Element.values()) if (e.team.equals(team)) farbe = e.farbe;
        return Component.text(p.getName(), farbe);
    }

    static void alle(String text, NamedTextColor farbe) {
        Bukkit.broadcast(p(Component.text(text, farbe)));
    }
}
