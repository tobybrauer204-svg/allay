package de.allay;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class Klassen implements Listener {
    static final List<String> NAMES = List.of("blitz", "feuer", "eis", "wind", "schatten", "natur");
    private final AllayPlugin plugin;
    private final Map<String, Long> cooldown = new HashMap<>();
    Klassen(AllayPlugin plugin) { this.plugin = plugin; }

    // Zettel: Rechtsklick -> Zettel weg, man wird zum Charakter
    void paper(Player p, String klasse) {
        p.getInventory().addItem(zettel(klasse)).values().forEach(r -> p.getWorld().dropItem(p.getLocation(), r));
    }

    ItemStack zettel(String klasse) {
        ItemStack item = new ItemStack(Material.PAPER);
        var meta = item.getItemMeta();
        meta.displayName(Component.text("Artefakt: " + klasse.toUpperCase(), NamedTextColor.GOLD));
        meta.lore(List.of(Component.text("Rechtsklick, um dieser Charakter zu werden"),
                Component.text("Angriff: " + need(false) + " Spieler töten und wiederbeleben"),
                Component.text("Ultimate: " + need(true) + " Spieler töten und wiederbeleben")));
        meta.setItemModel(new org.bukkit.NamespacedKey("allay", "artefakt_" + klasse));
        meta.getPersistentDataContainer().set(plugin.gearKey, PersistentDataType.STRING, "zettel:" + klasse);
        item.setItemMeta(meta);
        return item;
    }

    int need(boolean ult) {
        return plugin.getConfig().getInt(ult ? "freischalten-ultimate" : "freischalten-angriff", ult ? 5 : 2);
    }

    void kill(Player killer, java.util.UUID victim) { add("kills." + killer.getUniqueId(), victim); }

    // Zählt nur, wenn man den Spieler vorher selbst getötet hat; jeder Spieler nur einmal
    void revive(Player helper, java.util.UUID victim) {
        if (!plugin.data.getStringList("kills." + helper.getUniqueId()).contains(victim.toString())) return;
        add("revived." + helper.getUniqueId(), victim);
        helper.sendMessage(Msg.p(Component.text(progress(helper), NamedTextColor.GOLD)));
    }

    private void add(String path, java.util.UUID id) {
        var list = new java.util.ArrayList<>(plugin.data.getStringList(path));
        if (list.contains(id.toString())) return;
        list.add(id.toString());
        plugin.data.set(path, list);
        plugin.save();
    }

    private int revived(Player p) { return plugin.data.getStringList("revived." + p.getUniqueId()).size(); }

    String progress(Player p) {
        int kills = plugin.data.getStringList("kills." + p.getUniqueId()).size();
        int done = revived(p);
        return "Getötet: " + kills + " | Wiederbelebt: " + done
                + " | Angriff " + (done >= need(false) ? "frei" : done + "/" + need(false))
                + " | Ultimate " + (done >= need(true) ? "frei" : done + "/" + need(true));
    }

    void give(Player p, String klasse) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        var meta = item.getItemMeta();
        meta.displayName(Component.text("Macht: " + klasse.toUpperCase(), NamedTextColor.LIGHT_PURPLE));
        meta.setItemModel(new org.bukkit.NamespacedKey("allay", "artefakt_" + klasse));
        meta.lore(List.of(Component.text("Rechtsklick: Angriff"), Component.text("Schleichen + Rechtsklick: Ultimate")));
        meta.getPersistentDataContainer().set(plugin.gearKey, PersistentDataType.STRING, "klasse:" + klasse);
        item.setItemMeta(meta);
        p.getInventory().addItem(item).values().forEach(r -> p.getWorld().dropItem(p.getLocation(), r));
        plugin.data.set("klasse." + p.getUniqueId(), klasse);
        plugin.save();
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getItem() == null || !e.getItem().hasItemMeta()) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String id = e.getItem().getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING);
        if (id != null && id.startsWith("zettel:")) {
            e.setCancelled(true);
            String neu = id.substring(7);
            if (!plugin.teams.darf(e.getPlayer(), neu)) {
                e.getPlayer().sendMessage(Msg.p(Component.text("Dieses Artefakt gehört dem Team " + neu.toUpperCase() + ".", NamedTextColor.RED)));
                return;
            }
            e.getItem().setAmount(e.getItem().getAmount() - 1);
            // alte Kristalle entfernen
            for (ItemStack s : e.getPlayer().getInventory().getContents()) {
                if (s == null || !s.hasItemMeta()) continue;
                String old = s.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING);
                if (old != null && old.startsWith("klasse:")) s.setAmount(0);
            }
            give(e.getPlayer(), neu);
            Effekte.alle(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
            Effekte.wolke(e.getPlayer().getLocation(), Particle.TOTEM_OF_UNDYING, 100);
            Effekte.ring(e.getPlayer().getLocation(), Particle.END_ROD, 2);
            e.getPlayer().sendMessage(Msg.p(Component.text("Du bist jetzt: " + neu.toUpperCase(), NamedTextColor.GOLD)));
            return;
        }
        if (id == null || !id.startsWith("klasse:")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        String k = id.substring(7);
        // Nur der eigene Kristall funktioniert
        if (!k.equals(plugin.data.getString("klasse." + p.getUniqueId()))) {
            p.sendMessage(Msg.p("Das ist nicht dein Artefakt."));
            return;
        }
        if (!plugin.teams.darf(p, k)) {
            p.sendMessage(Msg.p(Component.text("Nur Team " + k.toUpperCase() + " kann das benutzen.", NamedTextColor.RED)));
            return;
        }
        boolean ult = p.isSneaking();
        if (revived(p) < need(ult)) {
            p.sendMessage(Msg.p(Component.text("Gesperrt! Töte " + need(ult) + " Spieler und belebe sie wieder. "
                    + progress(p), NamedTextColor.RED)));
            return;
        }
        String key = p.getUniqueId() + (ult ? ":u" : ":a");
        long now = System.currentTimeMillis();
        long rest = cooldown.getOrDefault(key, 0L) - now;
        if (rest > 0) {
            p.sendMessage(Msg.p(Component.text("Noch " + (rest / 1000 + 1) + "s warten.", NamedTextColor.GRAY)));
            return;
        }
        cooldown.put(key, now + (ult ? 90_000L : 15_000L));
        Effekte.wolke(p.getLocation(), partikelVon(k), ult ? 100 : 30);
        if (ult) Effekte.ring(p.getLocation(), partikelVon(k), 4);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 1f, ult ? 0.6f : 1.4f);
        if (ult) ultimate(p, k); else attack(p, k);
    }

    private Particle partikelVon(String k) {
        return switch (k) {
            case "blitz" -> Particle.ELECTRIC_SPARK;
            case "feuer" -> Particle.FLAME;
            case "eis" -> Particle.SNOWFLAKE;
            case "wind" -> Particle.CLOUD;
            case "schatten" -> Particle.SQUID_INK;
            default -> Particle.HAPPY_VILLAGER;
        };
    }

    private void attack(Player p, String k) {
        if (k.equals("wind")) {
            p.setVelocity(p.getLocation().getDirection().multiply(1.8).setY(0.6));
            effect(p, PotionEffectType.SLOW_FALLING, 5, 0);
            return;
        }
        if (k.equals("natur")) {
            effect(p, PotionEffectType.REGENERATION, 6, 1);
            p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1, 0), 10, 0.5, 0.5, 0.5);
            return;
        }
        if (k.equals("schatten")) {
            effect(p, PotionEffectType.INVISIBILITY, 5, 0);
            effect(p, PotionEffectType.SPEED, 5, 1);
            return;
        }
        if (!(p.getTargetEntity(25) instanceof LivingEntity t)) {
            p.sendMessage(Msg.p("Kein Ziel."));
            cooldown.remove(p.getUniqueId() + ":a");
            return;
        }
        hit(p, t, k, 5);
    }

    private void ultimate(Player p, String k) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1f);
        if (k.equals("natur")) {
            effect(p, PotionEffectType.INSTANT_HEALTH, 1, 2);
            effect(p, PotionEffectType.RESISTANCE, 8, 1);
            return;
        }
        for (var entity : p.getNearbyEntities(8, 5, 8)) {
            if (!(entity instanceof LivingEntity t)) continue;
            hit(p, t, k, 6);
            if (k.equals("wind")) t.setVelocity(t.getLocation().toVector().subtract(p.getLocation().toVector())
                    .setY(0).normalize().multiply(1.5).setY(0.9));
            if (k.equals("schatten")) effect(t, PotionEffectType.BLINDNESS, 6, 0);
        }
    }

    private void hit(Player p, LivingEntity t, String k, double damage) {
        Location at = t.getLocation();
        t.damage(damage, p);
        switch (k) {
            case "blitz" -> at.getWorld().strikeLightningEffect(at);
            case "feuer" -> {
                t.setFireTicks(100);
                at.getWorld().spawnParticle(Particle.FLAME, at.add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.05);
            }
            case "eis" -> {
                effect(t, PotionEffectType.SLOWNESS, 5, 3);
                t.setFreezeTicks(200);
                at.getWorld().spawnParticle(Particle.SNOWFLAKE, at.add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.02);
            }
            default -> {}
        }
    }

    private void effect(LivingEntity e, PotionEffectType type, int seconds, int level) {
        e.addPotionEffect(new PotionEffect(type, seconds * 20, level));
    }
}
