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
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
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
            make(p, Material.NETHERITE_HELMET, "helm", "Allay-Helm", "Resistenz III", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_CHESTPLATE, "chest", "Allay-Brustplatte", "20 Herzen", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_LEGGINGS, "legs", "Allay-Hose", "Speed II", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_BOOTS, "boots", "Allay-Stiefel", "Kein Fallschaden", Enchantment.PROTECTION, 4),
            make(p, Material.NETHERITE_SWORD, "sword", "Allay-Schwert", "Stärke III | Rechtsklick: Allay-Flug", Enchantment.SHARPNESS, 5));
    }

    private boolean is(ItemStack item, String id) {
        return item != null && item.hasItemMeta()
                && id.equals(item.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING));
    }

    void tick(Player p) {
        // während des Götter-Rituals noch nicht aktiv
        if (plugin.ruestung.imRitual(p)) return;
        var inv = p.getInventory();
        if (is(inv.getHelmet(), "helm")) effect(p, PotionEffectType.RESISTANCE, 2);
        if (is(inv.getLeggings(), "legs")) effect(p, PotionEffectType.SPEED, 1);
        if (is(inv.getItemInMainHand(), "sword")) effect(p, PotionEffectType.STRENGTH, 2);
        // Brustplatte: 10 zusätzliche Herzen = 20 insgesamt
        var leben = p.getAttribute(Attribute.MAX_HEALTH);
        NamespacedKey key = new NamespacedKey(plugin, "herzen");
        boolean an = is(inv.getChestplate(), "chest");
        boolean hat = leben.getModifier(key) != null;
        if (an && !hat) leben.addModifier(new AttributeModifier(key, 20, AttributeModifier.Operation.ADD_NUMBER));
        if (!an && hat) leben.removeModifier(key);
    }

    private void effect(Player p, PotionEffectType type, int stufe) {
        p.addPotionEffect(new PotionEffect(type, 30, stufe, true, false));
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

    // Die einzige Mace kommt aus dem Ritual, Craften ist gesperrt
    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (e.getRecipe().getResult().getType() != Material.MACE) return;
        e.setCancelled(true);
        e.getWhoClicked().sendMessage(Msg.p("Die Mace gibt es nur durch das Altar-Ritual."));
    }

    @EventHandler
    public void onCrafter(CrafterCraftEvent e) {
        if (e.getResult().getType() == Material.MACE) e.setCancelled(true);
    }
}
