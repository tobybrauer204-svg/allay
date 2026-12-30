package de.allay;

import java.util.*;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/** Großer Altar: 6 Artefakte -> Kreis -> Mitte -> die einmalige Mace. */
public class Ritual implements Listener {
    private final AllayPlugin plugin;
    private final Map<String, ItemDisplay> schwebend = new HashMap<>();
    private BukkitTask animation;
    Ritual(AllayPlugin plugin) { this.plugin = plugin; }

    private Location mitte() { return plugin.data.getLocation("ritual"); }

    private Location platz(Location m, int i, double radius, double hoehe, double drehung) {
        double w = Math.PI * 2 * i / Klassen.NAMES.size() + drehung;
        return new Location(m.getWorld(), m.getX() + Math.cos(w) * radius, m.getY() + hoehe, m.getZ() + Math.sin(w) * radius);
    }

    void bauen(Location feet) {
        abbrechen();
        Block b = feet.getBlock();
        for (int x = -7; x <= 7; x++)
            for (int z = -7; z <= 7; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 7.3) continue;
                Material m = d > 6.3 ? Material.CRYING_OBSIDIAN : d <= 1.5 ? Material.AMETHYST_BLOCK
                        : (x == 0 || z == 0) ? Material.CHISELED_QUARTZ_BLOCK : Material.DEEPSLATE_TILES;
                b.getRelative(x, -1, z).setType(m);
                for (int y = 0; y <= 5; y++) b.getRelative(x, y, z).setType(Material.AIR);
            }
        Location m = b.getLocation().add(0.5, 0, 0.5);
        Material[] spitze = {Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.PACKED_ICE,
                Material.QUARTZ_BLOCK, Material.CRYING_OBSIDIAN, Material.VERDANT_FROGLIGHT};
        for (int i = 0; i < 6; i++) {
            Block s = platz(m, i, 5, 0, 0).getBlock();
            s.setType(Material.POLISHED_BLACKSTONE_WALL);
            s.getRelative(0, 1, 0).setType(spitze[i]);
        }
        plugin.data.set("ritual", m);
        plugin.save();
    }

    private String element(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        String id = s.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING);
        if (id == null || !(id.startsWith("zettel:") || id.startsWith("klasse:"))) return null;
        return id.substring(id.indexOf(':') + 1);
    }

    private ItemDisplay anzeige(Location at, ItemStack stack) {
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(stack);
            d.setPersistent(false);
            d.setBillboard(org.bukkit.entity.Display.Billboard.VERTICAL);
            d.setGlowing(true);
            d.setTeleportDuration(2);
        });
    }

    // Läuft zweimal pro Sekunde
    void tick() {
        Location m = mitte();
        if (m == null || animation != null || !m.isChunkLoaded()) return;
        for (Item item : m.getWorld().getNearbyEntitiesByType(Item.class, m, 7, 4)) {
            ItemStack stack = item.getItemStack();
            String el = element(stack);
            if (el == null || plugin.data.getBoolean("mace") || plugin.data.contains("ritualteile." + el)) continue;
            ItemStack eins = stack.clone();
            eins.setAmount(1);
            plugin.data.set("ritualteile." + el, eins);
            plugin.save();
            if (stack.getAmount() > 1) { stack.setAmount(stack.getAmount() - 1); item.setItemStack(stack); }
            else item.remove();
            Effekte.alle(Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f);
            Effekte.wolke(m, Particle.END_ROD, 60);
            Msg.alle("Das Artefakt " + el.toUpperCase() + " liegt auf dem Altar! ("
                    + Klassen.NAMES.stream().filter(k -> plugin.data.contains("ritualteile." + k)).count() + "/6)",
                    NamedTextColor.LIGHT_PURPLE);
        }
        int da = 0;
        for (int i = 0; i < 6; i++) {
            String el = Klassen.NAMES.get(i);
            ItemStack s = plugin.data.getItemStack("ritualteile." + el);
            if (s == null) continue;
            da++;
            Location at = platz(m, i, 5, 2.6, 0);
            ItemDisplay d = schwebend.get(el);
            if (d == null || !d.isValid()) schwebend.put(el, anzeige(at, s));
            m.getWorld().spawnParticle(Particle.ENCHANT, at, 12, 0.3, 0.3, 0.3, 0.5);
        }
        if (da == 6) starten(m);
    }

    private void starten(Location m) {
        Msg.alle("Alle 6 Artefakte sind vereint. Das Ritual beginnt!", NamedTextColor.GOLD);
        Effekte.alle(Sound.ENTITY_WITHER_SPAWN, 0.8f);
        int[] t = {0};
        double[] winkel = {0};
        animation = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int n = t[0]++;
            // erst hochsteigen, dann immer schneller drehen, am Ende zur Mitte
            double hoehe = 2.6 + Math.min(1, n / 40.0) * 1.4;
            double tempo = n < 40 ? 0 : 0.04 + Math.min(1, (n - 40) / 140.0) * 0.55;
            double radius = n < 160 ? 5 : 5 * Math.max(0, 1 - (n - 160) / 60.0);
            winkel[0] += tempo;
            for (int i = 0; i < 6; i++) {
                ItemDisplay d = schwebend.get(Klassen.NAMES.get(i));
                Location at = platz(m, i, radius, hoehe, winkel[0]);
                if (d != null && d.isValid()) d.teleport(at);
                var el = Waffen.Element.values();
                for (var e : el) if (e.team.equals(Klassen.NAMES.get(i)))
                    m.getWorld().spawnParticle(e.partikel, at, 3, 0.05, 0.05, 0.05, 0.01);
            }
            if (n % 10 == 0) m.getWorld().playSound(m, Sound.BLOCK_BEACON_AMBIENT, 3f, 0.5f + n / 150f);
            if (n >= 220) fertig(m);
        }, 0L, 1L);
    }

    private void fertig(Location m) {
        animation.cancel();
        animation = null;
        schwebend.values().forEach(ItemDisplay::remove);
        schwebend.clear();
        plugin.data.set("ritualteile", null);
        plugin.data.set("mace", true);
        plugin.save();
        Location at = m.clone().add(0, 1.5, 0);
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 2);
        at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at, 300, 1, 1, 1, 0.6);
        for (int i = 0; i < 6; i++) at.getWorld().strikeLightningEffect(platz(m, i, 5, 0, 0));
        Item item = at.getWorld().dropItem(at, plugin.mace.item());
        item.setVelocity(new org.bukkit.util.Vector());
        item.setGravity(false);
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        item.setGlowing(true);
        Effekte.alle(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        Msg.alle("Die Allay-Mace wurde geschmiedet! Es gibt sie nur 1 Mal.", NamedTextColor.GOLD);
    }

    // Artefakte zurückgeben und Animation stoppen
    void abbrechen() {
        if (animation != null) animation.cancel();
        animation = null;
        schwebend.values().forEach(ItemDisplay::remove);
        schwebend.clear();
        Location m = mitte();
        if (m == null) return;
        for (String el : Klassen.NAMES) {
            ItemStack s = plugin.data.getItemStack("ritualteile." + el);
            // außerhalb des Altars ablegen, sonst werden sie sofort wieder eingezogen
            if (s != null) m.getWorld().dropItem(m.clone().add(9, 1, 0), s);
        }
        plugin.data.set("ritualteile", null);
        plugin.save();
    }

    void herunterfahren() {
        if (animation != null) animation.cancel();
        schwebend.values().forEach(ItemDisplay::remove);
    }

    private boolean geschuetzt(Block b) {
        Location m = mitte();
        if (m == null || !b.getWorld().equals(m.getWorld())) return false;
        int dy = b.getY() - m.getBlockY();
        return dy >= -1 && dy <= 1 && Math.hypot(b.getX() - m.getBlockX(), b.getZ() - m.getBlockZ()) <= 7.3
                && !b.getType().isAir();
    }

    @EventHandler public void onBreak(BlockBreakEvent e) {
        if (geschuetzt(e.getBlock()) && !e.getPlayer().hasPermission("allay.admin")) e.setCancelled(true);
    }
    @EventHandler public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(this::geschuetzt); }
    @EventHandler public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(this::geschuetzt); }
}
