package de.teamler;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class Menu implements Listener {
    private static final class Holder implements InventoryHolder {
        Inventory inv;
        final boolean main;
        int category, page;
        Holder(boolean main) { this.main = main; }
        public Inventory getInventory() { return inv; }
    }

    private record Category(String title, Material icon, List<String> names) {}

    private static final List<Category> CATEGORIES = List.of(
        new Category("\u2605 Meine OP-Waffe", Material.NETHER_STAR, List.of(Items.SPECIAL)),
        new Category("Schwerter", Material.NETHERITE_SWORD, Items.SWORDS),
        new Category("\u00c4xte", Material.NETHERITE_AXE, Items.AXES),
        new Category("Spitzhacken", Material.NETHERITE_PICKAXE, Items.PICKS),
        new Category("Schaufeln", Material.NETHERITE_SHOVEL, Items.SHOVELS),
        new Category("Sensen", Material.NETHERITE_HOE, Items.SCYTHES),
        new Category("Speere", Material.NETHERITE_SPEAR, Items.SPEARS),
        new Category("Streitkolben", Material.MACE, Items.MACES),
        new Category("Majestica", Material.DIAMOND_SWORD, Items.MAJESTICA),
        new Category("B\u00f6gen", Material.BOW, List.of("Bogen")));

    private static Inventory create(boolean main, int size, String title) {
        Holder h = new Holder(main);
        h.inv = Bukkit.createInventory(h, size, Component.text(title));
        return h.inv;
    }

    static void openMain(Player p) {
        Inventory inv = create(true, 18, "Teamler Menu");
        for (int i = 0; i < CATEGORIES.size(); i++) {
            ItemStack icon = new ItemStack(CATEGORIES.get(i).icon());
            var meta = icon.getItemMeta();
            meta.displayName(Component.text(CATEGORIES.get(i).title()));
            icon.setItemMeta(meta);
            inv.setItem(i, icon);
        }
        inv.setItem(13, Items.make(Material.COMMAND_BLOCK, Items.HOLE));
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getInventory() || e.getCurrentItem() == null) return;
        Player p = (Player) e.getWhoClicked();
        int slot = e.getSlot();
        if (h.main && slot < CATEGORIES.size()) openCategory(p, slot, 0);
        else if (!h.main && slot >= 45) {
            if (slot == 49) openMain(p);
            else if (slot == 45 && h.page > 0) openCategory(p, h.category, h.page - 1);
            else if (slot == 53 && (h.page + 1) * 45 < CATEGORIES.get(h.category).names().size())
                openCategory(p, h.category, h.page + 1);
        } else p.getInventory().addItem(e.getCurrentItem().clone());
    }

    private static void openCategory(Player p, int index, int page) {
        Category c = CATEGORIES.get(index);
        Inventory inv = create(false, 54, c.title() + " - Seite " + (page + 1));
        Holder h = (Holder) inv.getHolder();
        h.category = index;
        h.page = page;
        for (int i = 0; i < 45 && page * 45 + i < c.names().size(); i++)
            inv.setItem(i, Items.weapon(c.names().get(page * 45 + i)));
        if (page > 0) inv.setItem(45, button("Vorherige Seite"));
        inv.setItem(49, button("Hauptmen\u00fc"));
        if ((page + 1) * 45 < c.names().size()) inv.setItem(53, button("N\u00e4chste Seite"));
        p.openInventory(inv);
    }

    private static ItemStack button(String name) {
        ItemStack i = new ItemStack(Material.ARROW);
        var meta = i.getItemMeta();
        meta.displayName(Component.text(name));
        i.setItemMeta(meta);
        return i;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
