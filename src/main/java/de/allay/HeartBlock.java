package de.allay;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class HeartBlock implements Listener {
    private final AllayPlugin plugin;
    HeartBlock(AllayPlugin plugin) { this.plugin = plugin; }

    ItemStack block() { return make(Material.COMMAND_BLOCK, "heartblock", "Allay-Herzblock"); }

    ItemStack pickaxe() {
        ItemStack item = make(Material.GOLDEN_PICKAXE, "pickaxe", "Allay-Spitzhacke");
        var meta = item.getItemMeta();
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
        meta.setEnchantmentGlintOverride(false);
        meta.setItemModel(new org.bukkit.NamespacedKey("allay", "pickaxe"));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack make(Material mat, String id, String name) {
        ItemStack item = new ItemStack(mat);
        var meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.AQUA));
        meta.getPersistentDataContainer().set(plugin.gearKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    private boolean is(ItemStack item, String id) {
        return item != null && item.hasItemMeta()
                && id.equals(item.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING));
    }

    private String key(Block b) { return b.getWorld().getName() + "," + b.getX() + "," + b.getY() + "," + b.getZ(); }

    private List<String> placed() { return new ArrayList<>(plugin.data.getStringList("heartblocks")); }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Block clicked = e.getClickedBlock();
        if (clicked == null || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        // Platzieren ohne OP: Block selbst setzen
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && is(e.getItem(), "heartblock")) {
            e.setCancelled(true);
            Block target = clicked.getRelative(e.getBlockFace());
            if (!target.isReplaceable()) return;
            target.setType(Material.COMMAND_BLOCK);
            e.getItem().setAmount(e.getItem().getAmount() - 1);
            List<String> list = placed();
            list.add(key(target));
            plugin.data.set("heartblocks", list);
            plugin.save();
            Location mitte = target.getLocation().add(0.5, 0, 0.5);
            Effekte.alle(Sound.BLOCK_BEACON_ACTIVATE, 1f);
            Effekte.wolke(mitte, Particle.END_ROD, 80);
            Effekte.ring(mitte, Particle.SOUL_FIRE_FLAME, 2);
        }
        // Abbauen nur mit der Allay-Spitzhacke (Linksklick)
        if (e.getAction() == Action.LEFT_CLICK_BLOCK && is(e.getItem(), "pickaxe")) {
            List<String> list = placed();
            if (!list.remove(key(clicked))) return;
            e.setCancelled(true);
            clicked.setType(Material.AIR);
            clicked.getWorld().dropItemNaturally(clicked.getLocation(), block());
            clicked.getWorld().playSound(clicked.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1f, 1f);
            Effekte.wolke(clicked.getLocation().add(0.5, 0, 0.5), Particle.END_ROD, 30);
            plugin.data.set("heartblocks", list);
            plugin.save();
        }
    }

    // Dauerhafte Partikel um jeden platzierten Commandblock
    private double winkel;

    void partikel() {
        winkel += 0.6;
        for (String s : placed()) {
            String[] t = s.split(",");
            var world = org.bukkit.Bukkit.getWorld(t[0]);
            if (world == null) continue;
            int x = Integer.parseInt(t[1]), y = Integer.parseInt(t[2]), z = Integer.parseInt(t[3]);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            Location mitte = new Location(world, x + 0.5, y + 0.5, z + 0.5);
            for (double versatz : new double[]{0, Math.PI}) {
                double w = winkel + versatz;
                world.spawnParticle(Particle.END_ROD, mitte.clone().add(Math.cos(w), 0.3, Math.sin(w)), 1, 0, 0, 0, 0);
            }
            world.spawnParticle(Particle.ENCHANT, mitte.clone().add(0, 1, 0), 8, 0.4, 0.3, 0.4, 0.5);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (placed().contains(key(e.getBlock()))) e.setCancelled(true);
    }

    @EventHandler
    public void onSpawn(ItemSpawnEvent e) {
        ItemStack s = e.getEntity().getItemStack();
        if (!is(s, "heartblock") && !is(s, "pickaxe")) return;
        e.getEntity().setInvulnerable(true);
        e.getEntity().setUnlimitedLifetime(true);
        e.getEntity().setGlowing(true);
    }
}
