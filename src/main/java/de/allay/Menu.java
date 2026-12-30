package de.allay;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.*;

/** /allay menu: Kategorien mit allen Items. */
public class Menu implements Listener {
    private final AllayPlugin plugin;
    Menu(AllayPlugin plugin) { this.plugin = plugin; }

    private static final class Seite implements InventoryHolder {
        Inventory inv;
        final Map<Integer, Runnable> klick = new HashMap<>();
        @Override public Inventory getInventory() { return inv; }
    }

    private static Component text(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private static Seite seite(int groesse, String titel) {
        Seite s = new Seite();
        s.inv = Bukkit.createInventory(s, groesse, text("Allay | " + titel, NamedTextColor.DARK_AQUA));
        return s;
    }

    private static ItemStack symbol(Material m, String name, NamedTextColor farbe) {
        ItemStack i = new ItemStack(m);
        var meta = i.getItemMeta();
        meta.displayName(text(name, farbe));
        i.setItemMeta(meta);
        return i;
    }

    private void knopf(Seite s, int slot, ItemStack icon, Runnable was) {
        s.inv.setItem(slot, icon);
        s.klick.put(slot, was);
    }

    private void gib(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(r -> p.getWorld().dropItem(p.getLocation(), r));
        p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1f, 1f);
    }

    private void vorlage(Seite s, Player p, int slot, ItemStack item) {
        knopf(s, slot, item, () -> gib(p, item.clone()));
    }

    private void oeffne(Player p, Seite s) {
        p.openInventory(s.inv);
        p.playSound(p, Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.2f);
    }

    void start(Player p) {
        Seite s = seite(27, "Menü");
        knopf(s, 10, symbol(Material.NETHERITE_SWORD, "Element-Waffen", NamedTextColor.RED), () -> waffen(p, Waffen.Element.FEUER));
        knopf(s, 11, symbol(Material.NETHERITE_CHESTPLATE, "Allay-Rüstung & Schwert", NamedTextColor.AQUA), () -> ruestung(p));
        knopf(s, 13, symbol(Material.COMMAND_BLOCK, "Commandblock & Werkzeug", NamedTextColor.GOLD), () -> werkzeug(p));
        knopf(s, 15, symbol(Material.PAPER, "Artefakte", NamedTextColor.LIGHT_PURPLE), () -> artefakte(p));
        knopf(s, 16, symbol(Material.MACE, "Allay-Mace", NamedTextColor.YELLOW), () -> mace(p));
        oeffne(p, s);
    }

    private void zurueck(Seite s, Player p, int slot) {
        knopf(s, slot, symbol(Material.ARROW, "Zurück", NamedTextColor.GRAY), () -> start(p));
    }

    private void waffen(Player p, Waffen.Element e) {
        Seite s = seite(36, "Waffen: " + e.titel);
        int slot = 9;
        for (Waffen.Waffe w : Waffen.alle()) {
            if (w.element() != e) continue;
            vorlage(s, p, w.form() == Waffen.Form.OP ? 4 : slot++, plugin.waffen.item(w));
        }
        Waffen.Element[] alle = Waffen.Element.values();
        for (int i = 0; i < alle.length; i++) {
            Waffen.Element el = alle[i];
            knopf(s, 28 + i + (i > 2 ? 1 : 0), symbol(el.icon, el.titel, el.farbe), () -> waffen(p, el));
        }
        zurueck(s, p, 0);
        oeffne(p, s);
    }

    private void ruestung(Player p) {
        Seite s = seite(27, "Rüstung");
        List<ItemStack> teile = Gear.all(plugin);
        for (int i = 0; i < teile.size(); i++) vorlage(s, p, 11 + i, teile.get(i));
        knopf(s, 22, symbol(Material.CHEST, "Alles nehmen", NamedTextColor.GREEN),
                () -> Gear.all(plugin).forEach(t -> gib(p, t)));
        zurueck(s, p, 18);
        oeffne(p, s);
    }

    private void werkzeug(Player p) {
        Seite s = seite(27, "Commandblock");
        vorlage(s, p, 12, plugin.heartBlock.block());
        vorlage(s, p, 14, plugin.heartBlock.pickaxe());
        zurueck(s, p, 18);
        oeffne(p, s);
    }

    private void artefakte(Player p) {
        Seite s = seite(27, "Artefakte");
        for (int i = 0; i < Klassen.NAMES.size(); i++)
            vorlage(s, p, 10 + i + (i > 2 ? 1 : 0), plugin.klassen.zettel(Klassen.NAMES.get(i)));
        zurueck(s, p, 18);
        oeffne(p, s);
    }

    private void mace(Player p) {
        Seite s = seite(27, "Mace");
        knopf(s, 13, plugin.mace.item(), () -> {
            if (plugin.data.getBoolean("mace")) {
                p.sendMessage(Msg.p("Die Mace gibt es schon. Zurücksetzen: /allay macereset"));
                return;
            }
            plugin.data.set("mace", true);
            plugin.save();
            gib(p, plugin.mace.item());
        });
        zurueck(s, p, 18);
        oeffne(p, s);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Seite s)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || !p.hasPermission("allay.admin")) return;
        if (e.getClickedInventory() != e.getInventory()) return;
        Runnable was = s.klick.get(e.getSlot());
        // erst im nächsten Tick, damit das Inventar sicher gewechselt werden kann
        if (was != null) Bukkit.getScheduler().runTask(plugin, was);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Seite) e.setCancelled(true);
    }
}
