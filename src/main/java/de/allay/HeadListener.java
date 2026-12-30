package de.allay;

import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Skull;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

public class HeadListener implements Listener {
    private final AllayPlugin plugin;
    HeadListener(AllayPlugin plugin) { this.plugin = plugin; }

    private ItemStack head(UUID id) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        var owner = Bukkit.getOfflinePlayer(id);
        meta.setOwningPlayer(owner);
        meta.displayName(Component.text("Seele von " + owner.getName(), NamedTextColor.AQUA));
        meta.getPersistentDataContainer().set(plugin.headKey, PersistentDataType.STRING, id.toString());
        item.setItemMeta(meta);
        return item;
    }

    private UUID owner(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String s = item.getItemMeta().getPersistentDataContainer().get(plugin.headKey, PersistentDataType.STRING);
        return s == null ? null : UUID.fromString(s);
    }

    private UUID owner(Block block) {
        if (!(block.getState() instanceof Skull skull)) return null;
        String s = skull.getPersistentDataContainer().get(plugin.headKey, PersistentDataType.STRING);
        return s == null ? null : UUID.fromString(s);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        plugin.setState(p.getUniqueId(), "DEAD");
        e.getDrops().add(head(p.getUniqueId()));
        Component meldung = Msg.name(plugin, p).append(Component.text(" ist gestorben", NamedTextColor.RED));
        if (p.getKiller() != null && !p.getKiller().equals(p))
            meldung = meldung.append(Component.text(" – getötet von ", NamedTextColor.RED)).append(Msg.name(plugin, p.getKiller()));
        e.deathMessage(Msg.p(meldung));
        Effekte.alle(Sound.ENTITY_WITHER_DEATH, 1.2f);
        Effekte.wolke(p.getLocation(), Particle.SOUL, 80);
        Effekte.ring(p.getLocation(), Particle.SOUL_FIRE_FLAME, 1.5);
        if (p.getKiller() != null && !p.getKiller().equals(p)) plugin.klassen.kill(p.getKiller(), p.getUniqueId());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && plugin.state(p.getUniqueId()) != null)
                p.kick(Msg.p(Component.text("Du hast dein Allay-Herz verloren!", NamedTextColor.RED)));
        });
    }

    @EventHandler
    public void onLogin(AsyncPlayerPreLoginEvent e) {
        String state = plugin.state(e.getUniqueId());
        if (state == null) return;
        String msg = state.equals("PERMA") ? "Dein Kopf wurde zerstört. Du bist für immer gebannt."
                : "Du bist tot. Jemand muss deinen Kopf auf einen Commandblock setzen.";
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, Msg.p(Component.text(msg, NamedTextColor.RED)));
    }

    // Köpfe auf dem Boden despawnen nicht und leuchten
    @EventHandler
    public void onSpawn(ItemSpawnEvent e) {
        if (owner(e.getEntity().getItemStack()) == null) return;
        e.getEntity().setUnlimitedLifetime(true);
        e.getEntity().setGlowing(true);
    }

    // Lava, Feuer, Kaktus, Explosion, Void -> permanent
    @EventHandler
    public void onRemove(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof Item item)) return;
        UUID id = owner(item.getItemStack());
        if (id == null || !"DEAD".equals(plugin.state(id))) return;
        switch (e.getCause()) {
            case DEATH, EXPLODE, OUT_OF_WORLD, DESPAWN -> {
                plugin.setState(id, "PERMA");
                Effekte.alle(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f);
                Effekte.wolke(item.getLocation(), Particle.LARGE_SMOKE, 80);
                Effekte.wolke(item.getLocation(), Particle.LAVA, 30);
                Bukkit.broadcast(Msg.p(Component.text("Der Kopf von " + Bukkit.getOfflinePlayer(id).getName()
                        + " ist weg. Für immer gebannt!", NamedTextColor.DARK_RED)));
            }
            default -> {}
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent e) {
        UUID id = owner(e.getItemInHand());
        if (id == null) return;
        Block block = e.getBlockPlaced();
        if (e.getBlockAgainst().getType() == Material.COMMAND_BLOCK
                && block.getRelative(BlockFace.DOWN).equals(e.getBlockAgainst())
                && "DEAD".equals(plugin.state(id)) && !plugin.finale.running()) {
            plugin.setState(id, null);
            plugin.klassen.revive(e.getPlayer(), id);
            Effekte.alle(Sound.ITEM_TOTEM_USE, 1f);
            Effekte.wolke(block.getLocation().add(0.5, 0, 0.5), Particle.TOTEM_OF_UNDYING, 120);
            Bukkit.broadcast(Msg.p(Component.text(Bukkit.getOfflinePlayer(id).getName() + " wurde wiederbelebt!", NamedTextColor.AQUA)));
            Bukkit.getScheduler().runTask(plugin, () -> block.setType(Material.AIR));
            return;
        }
        if (block.getState() instanceof Skull skull) {
            skull.getPersistentDataContainer().set(plugin.headKey, PersistentDataType.STRING, id.toString());
            skull.update();
        }
    }

    // Platzierte Köpfe geschützt: Abbauen gibt den Kopf zurück
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        UUID id = owner(e.getBlock());
        if (id == null) return;
        e.setDropItems(false);
        e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation(), head(id));
    }

    // Kopfblöcke vor Explosion, Wasser, Lava und Kolben schützen
    private void protect(List<Block> blocks) { blocks.removeIf(b -> owner(b) != null); }

    @EventHandler public void onExplode(EntityExplodeEvent e) { protect(e.blockList()); }
    @EventHandler public void onBlockExplode(BlockExplodeEvent e) { protect(e.blockList()); }
    @EventHandler public void onFlow(BlockFromToEvent e) { if (owner(e.getToBlock()) != null) e.setCancelled(true); }
    @EventHandler public void onPush(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> owner(b) != null)) e.setCancelled(true);
    }
    @EventHandler public void onDispense(BlockDispenseEvent e) { if (owner(e.getItem()) != null) e.setCancelled(true); }
}
