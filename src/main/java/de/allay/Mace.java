package de.allay;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/** Die einmalige Allay-Mace mit allen Element-Fähigkeiten. */
public class Mace implements Listener {
    private final AllayPlugin plugin;
    private final Map<String, Long> cooldown = new HashMap<>();
    private final Map<UUID, Waffen.Element> wahl = new HashMap<>();
    private final Set<UUID> springt = new HashSet<>();
    // true, während eine Fähigkeit Schaden macht (kein extra Blitz)
    boolean faehigkeit;
    Mace(AllayPlugin plugin) { this.plugin = plugin; }

    ItemStack item() {
        ItemStack item = new ItemStack(Material.MACE);
        var meta = item.getItemMeta();
        meta.displayName(Component.text("Allay-Mace", NamedTextColor.AQUA, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Rechtsklick: Himmelssprung + Bodenknall"),
                Component.text("Schleichen + F: Element wählen"),
                Component.text("Schleichen + Rechtsklick: Element-Ultimate"),
                Component.text("Treffer: Blitzschlag")));
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.DENSITY, 5, true);
        meta.addEnchant(Enchantment.WIND_BURST, 2, true);
        meta.setEnchantmentGlintOverride(false);
        meta.setItemModel(new NamespacedKey("allay", "godmace"));
        meta.getPersistentDataContainer().set(plugin.gearKey, PersistentDataType.STRING, "godmace");
        item.setItemMeta(meta);
        return item;
    }

    private boolean is(ItemStack s) {
        return s != null && s.hasItemMeta() && "godmace".equals(
                s.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING));
    }

    private boolean bereit(Player p, String art, int sekunden) {
        String k = p.getUniqueId() + art;
        long rest = cooldown.getOrDefault(k, 0L) - System.currentTimeMillis();
        if (rest > 0) {
            p.sendMessage(Msg.p("Noch " + (rest / 1000 + 1) + "s warten."));
            return false;
        }
        cooldown.put(k, System.currentTimeMillis() + sekunden * 1000L);
        return true;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !is(e.getItem())) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (p.isSneaking()) {
            Waffen.Element el = wahl.getOrDefault(p.getUniqueId(), Waffen.Element.FEUER);
            if (bereit(p, el.name(), plugin.getConfig().getInt("waffen-cooldown-op", 60))) plugin.waffen.ultimate(p, el);
        } else if (bereit(p, "sprung", plugin.getConfig().getInt("mace-sprung-cooldown", 10))) sprung(p);
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking() || !is(e.getOffHandItem())) return;
        e.setCancelled(true);
        var alle = Waffen.Element.values();
        var neu = alle[(wahl.getOrDefault(p.getUniqueId(), Waffen.Element.FEUER).ordinal() + 1) % alle.length];
        wahl.put(p.getUniqueId(), neu);
        p.sendActionBar(Msg.p(Component.text("Element: " + neu.titel, neu.farbe)));
        p.playSound(p, Sound.UI_BUTTON_CLICK, 1f, 1.5f);
    }

    private void sprung(Player p) {
        springt.add(p.getUniqueId());
        p.setVelocity(p.getLocation().getDirection().multiply(0.6).setY(1.7));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 2f, 0.8f);
        Effekte.wolke(p.getLocation(), Particle.CLOUD, 60);
        int[] t = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            t[0]++;
            if (!p.isOnline() || p.isDead() || t[0] > 160) { springt.remove(p.getUniqueId()); task.cancel(); return; }
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation(), 3, 0.2, 0.2, 0.2, 0.01);
            if (t[0] < 8 || !(p.isOnGround() || p.isInWater())) return;
            task.cancel();
            knall(p);
            Bukkit.getScheduler().runTaskLater(plugin, () -> springt.remove(p.getUniqueId()), 5L);
        }, 1L, 1L);
    }

    // Bodenknall: 10 Blöcke Radius
    private void knall(Player p) {
        Location mitte = p.getLocation();
        mitte.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, mitte, 3, 1, 0, 1, 0);
        mitte.getWorld().playSound(mitte, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.7f);
        mitte.getWorld().playSound(mitte, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
        for (int r = 2; r <= 10; r += 2) Effekte.ring(mitte, Particle.CAMPFIRE_COSY_SMOKE, r);
        double schaden = plugin.getConfig().getDouble("mace-knall-schaden", 12);
        for (LivingEntity t : plugin.waffen.gegner(p, mitte, 10)) {
            faehigkeit = true;
            t.damage(schaden, p);
            faehigkeit = false;
            t.setVelocity(new Vector(0, 0.9, 0));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (faehigkeit || !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t)) return;
        // Nur echte Nahkampfschläge, nicht der Schaden der Fähigkeiten
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !is(p.getInventory().getItemInMainHand())) return;
        if (p.getAttackCooldown() < 0.9f) return;
        t.getWorld().strikeLightningEffect(t.getLocation());
        Effekte.wolke(t.getLocation(), Particle.ELECTRIC_SPARK, 50);
        e.setDamage(e.getDamage() + 4);
    }

    @EventHandler
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && springt.contains(e.getEntity().getUniqueId()))
            e.setCancelled(true);
    }
}
