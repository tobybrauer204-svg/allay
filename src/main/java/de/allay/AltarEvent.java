package de.allay;

import java.util.List;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

public class AltarEvent implements Listener {
    static final List<String> PIECES = List.of("helm", "chest", "legs", "boots", "sword");
    private final AllayPlugin plugin;
    private Item item;
    private BukkitTask task;
    private BossBar bar;
    private int left;

    AltarEvent(AllayPlugin plugin) { this.plugin = plugin; }

    Location altar() { return plugin.data.getLocation("altar"); }

    // 3x3 Quarz mit Amethyst in der Mitte, unter den Füßen des Admins
    void build(Player p) {
        Block feet = p.getLocation().getBlock();
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                feet.getRelative(x, -1, z).setType(x == 0 && z == 0 ? Material.AMETHYST_BLOCK : Material.QUARTZ_BLOCK);
        plugin.data.set("altar", feet.getLocation().add(0.5, 0, 0.5));
        plugin.save();
    }

    String start(ItemStack stack) {
        Location loc = altar();
        if (loc == null) return "Erst einen Altar bauen: /allay altar";
        if (item != null) return "Es läuft schon ein Event.";
        loc.getChunk().addPluginChunkTicket(plugin);
        item = loc.getWorld().dropItem(loc.clone().add(0, 0.8, 0), stack);
        item.setVelocity(new org.bukkit.util.Vector());
        item.setGravity(false);
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        item.setPersistent(false);
        item.setGlowing(true);
        item.setCanPlayerPickup(false);
        item.setCanMobPickup(false);
        left = Math.max(1, plugin.getConfig().getInt("event-countdown-sekunden", 60));
        int total = left;
        bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        Bukkit.broadcast(Msg.p(Component.text("Allay-Event! Altar bei X " + loc.getBlockX() + " Y " + loc.getBlockY()
                + " Z " + loc.getBlockZ() + " (" + loc.getWorld().getName() + ")", NamedTextColor.AQUA)));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!item.isValid()) { stop(); return; }
            loc.getWorld().spawnParticle(Particle.END_ROD, loc.clone().add(0, 1, 0), 20, 0.3, 0.8, 0.3, 0.02);
            if (left > 0) {
                bar.name(Msg.p(Component.text("Allay-Item frei in " + left + "s", NamedTextColor.AQUA)));
                bar.progress((float) left / total);
                Bukkit.getOnlinePlayers().forEach(p -> p.showBossBar(bar));
                left--;
            } else if (!item.canPlayerPickup()) {
                item.setCanPlayerPickup(true);
                hideBar();
                Bukkit.broadcast(Msg.p(Component.text("Das Allay-Item ist frei!", NamedTextColor.GOLD)));
                loc.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1f);
            }
        }, 0L, 20L);
        return "Event gestartet.";
    }

    private void hideBar() {
        if (bar != null) Bukkit.getOnlinePlayers().forEach(p -> p.hideBossBar(bar));
    }

    private void end() {
        if (task != null) task.cancel();
        hideBar();
        if (altar() != null) altar().getChunk().removePluginChunkTicket(plugin);
        item = null;
    }

    void stop() {
        if (item != null) item.remove();
        end();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!e.getItem().equals(item)) return;
        Bukkit.broadcast(Msg.p(Component.text(e.getEntity().getName() + " hat das Allay-Item geholt!", NamedTextColor.GOLD)));
        end();
    }

    // Admin wirft ein Allay-Teil nahe am Altar hin -> Event startet
    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Location loc = altar();
        ItemStack stack = e.getItemDrop().getItemStack();
        if (loc == null || item != null || !e.getPlayer().hasPermission("allay.admin")
                || !e.getPlayer().getWorld().equals(loc.getWorld())
                || e.getPlayer().getLocation().distanceSquared(loc) > 25
                || !stack.getItemMeta().getPersistentDataContainer().has(plugin.gearKey, PersistentDataType.STRING)) return;
        ItemStack copy = stack.clone();
        e.getItemDrop().remove();
        start(copy);
    }

    private boolean isAltar(Block b) {
        Location l = altar();
        return l != null && b.getWorld().equals(l.getWorld()) && b.getY() == l.getBlockY() - 1
                && Math.abs(b.getX() - l.getBlockX()) <= 1 && Math.abs(b.getZ() - l.getBlockZ()) <= 1;
    }

    @EventHandler public void onBreak(BlockBreakEvent e) {
        if (isAltar(e.getBlock()) && !e.getPlayer().hasPermission("allay.admin")) e.setCancelled(true);
    }
    @EventHandler public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(this::isAltar); }
    @EventHandler public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(this::isAltar); }
}
