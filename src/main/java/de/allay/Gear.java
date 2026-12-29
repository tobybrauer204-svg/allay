package de.allay;

import org.bukkit.NamespacedKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class Gear implements Listener {
    private final AllayPlugin plugin;
    private final Map<UUID, Long> cooldown = new HashMap<>();
    Gear(AllayPlugin plugin) { this.plugin = plugin; }

    private static ItemStack make(AllayPlugin plugin, Material mat, String id, String name, String ability, Enchantment ench, int level) {
        ItemStack item = new ItemStack(mat);
        var meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.AQUA));
        meta.lore(List.of(Component.text(ability, NamedTextColor.GRAY)));
        meta.setUnbreakable(true);
        meta.addEnchant(ench, level, true);
        meta.setEnchantmentGlintOverride(false);
        meta.setItemModel(new NamespacedKey("allay", id));
        EquipmentSlot slot = switch (id) {
            case "helm" -> EquipmentSlot.HEAD;
            case "chest" -> EquipmentSlot.CHEST;
            case "legs" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> null;
        };
        if (slot != null) {
            var equippable = meta.getEquippable();
            equippable.setSlot(slot);
            equippable.setModel(new NamespacedKey("allay", "allay"));
            meta.setEquippable(equippable);
        }
        meta.getPersistentDataContainer().set(plugin.gearKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    static List<ItemStack> all(AllayPlugin p) {
        return List.of(
            make(p, Material.NETHERITE_HELMET, "helm", "Allay-Helm", "Nachtsicht", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_CHESTPLATE, "chest", "Allay-Brustplatte", "Absorption (extra Herzen)", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_LEGGINGS, "legs", "Allay-Hose", "Schnelligkeit", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_BOOTS, "boots", "Allay-Stiefel", "Kein Fallschaden", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_SWORD, "sword", "Allay-Schwert", "Rechtsklick: Allay-Flug nach vorne", Enchantment.SHARPNESS, 5));
    }

    private boolean is(ItemStack item, String id) {
        return item != null && item.hasItemMeta()
                && id.equals(item.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING));
    }

    void tick(Player p) {
        var inv = p.getInventory();
        if (is(inv.getHelmet(), "helm")) effect(p, PotionEffectType.NIGHT_VISION, 300);
        if (is(inv.getLeggings(), "legs")) effect(p, PotionEffectType.SPEED, 40);
        // Absorption nicht jede Sekunde neu, sonst wäre man unsterblich
        if (is(inv.getChestplate(), "chest") && !p.hasPotionEffect(PotionEffectType.ABSORPTION))
            effect(p, PotionEffectType.ABSORPTION, 600);
    }

    private void effect(Player p, PotionEffectType type, int ticks) {
        p.addPotionEffect(new PotionEffect(type, ticks, 0, true, false));
    }

    @EventHandler
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p
                && is(p.getInventory().getBoots(), "boots")) e.setCancelled(true);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !is(e.getItem(), "sword")) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        if (cooldown.getOrDefault(p.getUniqueId(), 0L) > now) return;
        cooldown.put(p.getUniqueId(), now + plugin.getConfig().getInt("dash-cooldown-sekunden") * 1000L);
        p.setVelocity(p.getLocation().getDirection().multiply(1.6));
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation(), 30, 0.4, 0.4, 0.4, 0.05);
        p.playSound(p.getLocation(), Sound.ENTITY_ALLAY_ITEM_THROWN, 1f, 1f);
    }

    // Nur eine Mace auf dem Server
    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (e.getRecipe().getResult().getType() != Material.MACE) return;
        // Nur normaler Linksklick mit leerem Cursor, damit wirklich genau eine entsteht
        if (plugin.data.getBoolean("mace") || !e.isLeftClick() || e.isShiftClick()
                || !e.getCursor().getType().isAir()) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage("Es darf nur eine Mace geben (normal linksklicken).");
            return;
        }
        plugin.data.set("mace", true);
        plugin.save();
    }

    @EventHandler
    public void onCrafter(CrafterCraftEvent e) {
        if (e.getResult().getType() == Material.MACE) e.setCancelled(true);
    }
}
