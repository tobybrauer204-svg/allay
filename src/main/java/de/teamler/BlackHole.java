package de.teamler;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Ablauf: 0-10 s Zuschauen, dann Sog, am Ende schrumpft das Loch. */
public class BlackHole implements Listener {
    private static final int WATCH = 200, END = 900;

    private static final class Part {
        BlockDisplay d; Vector offset; float size, stretch; int kind; Quaternionf rot;
    }
    private record Flying(BlockDisplay d, int[] age) {}

    private final Teamler plugin;
    private final List<Part> parts = new ArrayList<>();
    private final List<Flying> flying = new ArrayList<>();
    private final Map<Block, BlockData> removed = new LinkedHashMap<>();
    private final Map<UUID, GameMode> modes = new HashMap<>();
    private List<int[]> offsets;
    private Location center;
    private Entity camera;
    private int t, cursor, radius;
    private long oldTime;
    private boolean running;

    BlackHole(Teamler plugin) { this.plugin = plugin; }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !Items.HOLE.equals(Items.id(e.getItem()))) return;
        e.setCancelled(true);
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || running) return;
        Player p = e.getPlayer();
        if (!p.hasPermission("teamler.use")) return;
        if (!p.isSneaking()) { p.sendActionBar(Component.text("Schleichen + Rechtsklick startet das Schwarze Loch")); return; }
        start(e.getClickedBlock().getLocation().add(0.5, 12, 0.5));
    }

    private void start(Location c) {
        running = true;
        center = c;
        t = 0;
        cursor = 0;
        World w = c.getWorld();
        oldTime = w.getTime();
        radius = Math.max(8, Math.min(64, plugin.getConfig().getInt("schwarzes-loch.radius", 32)));
        buildOffsets();
        buildModel();
        Location view = c.clone().add(0, 4, -18);
        view.setDirection(c.toVector().subtract(view.toVector()));
        camera = w.spawn(view, ArmorStand.class, a -> {
            a.setInvisible(true); a.setGravity(false); a.setMarker(true); a.setPersistent(false);
        });
        for (Player p : w.getPlayers()) watch(p);
        w.playSound(c, Sound.ENTITY_WITHER_SPAWN, 10f, 0.5f);
    }

    private void watch(Player p) {
        modes.put(p.getUniqueId(), p.getGameMode());
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(camera.getLocation());
        p.setSpectatorTarget(camera);
        p.showTitle(Title.title(Component.text("Ein Schwarzes Loch entsteht"), Component.text("Die Zeit bleibt stehen...")));
    }

    private void buildOffsets() {
        offsets = new ArrayList<>();
        for (int x = -radius; x <= radius; x++)
            for (int y = -radius; y <= radius; y++)
                for (int z = -radius; z <= radius; z++)
                    if (x * x + y * y + z * z <= radius * radius) offsets.add(new int[]{x, y, z});
        offsets.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1] + o[2] * o[2]));
    }

    private void add(Material m, int kind, Vector offset, float size, float stretch, Quaternionf rot) {
        Part part = new Part();
        part.kind = kind; part.offset = offset; part.size = size; part.stretch = stretch; part.rot = rot;
        part.d = center.getWorld().spawn(center, BlockDisplay.class, d -> {
            d.setBlock(m.createBlockData());
            d.setBrightness(kind == 2 ? new Display.Brightness(6, 6) : new Display.Brightness(15, 15));
            d.setInterpolationDuration(2);
            d.setTeleportDuration(2);
            d.setViewRange(4f);
            d.setPersistent(false);
        });
        parts.add(part);
    }

    private void buildModel() {
        // Kern: gedrehte Wuerfel ergeben eine runde schwarze Kugel
        for (int i = 0; i < 10; i++) {
            Quaternionf q = new Quaternionf().rotateXYZ(i * 0.53f, i * 0.91f, i * 0.37f);
            add(Material.BLACK_CONCRETE, 0, new Vector(), 3.2f, 1f, q);
        }
        // zwei schraege lila Ringe
        for (int ring = 0; ring < 2; ring++) {
            Quaternionf tilt = new Quaternionf().rotateZ(ring == 0 ? 0.45f : 0.2f).rotateX(ring == 0 ? 0.3f : -0.25f);
            float r = ring == 0 ? 4.2f : 3.2f;
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                Vector3f pos = tilt.transform(new Vector3f((float) Math.cos(a) * r, 0, (float) Math.sin(a) * r));
                Quaternionf q = new Quaternionf(tilt).rotateY((float) -a);
                add(ring == 0 ? Material.PEARLESCENT_FROGLIGHT : Material.PURPUR_BLOCK, 1, Vector.fromJOML(pos), 0.14f,
                    r * 0.95f, q);
            }
        }
        // schwebende Obsidian-Brocken
        Random rnd = new Random(7);
        for (int group = 0; group < 6; group++) {
            double a = Math.PI * 2 * group / 6;
            Vector base = new Vector(Math.cos(a) * 4, (group % 3 - 1) * 2.0, Math.sin(a) * 4);
            for (int i = 0; i < 6; i++) {
                Vector o = base.clone().add(new Vector(rnd.nextDouble() - .5, rnd.nextDouble() - .5, rnd.nextDouble() - .5).multiply(2.2));
                add(i % 3 == 0 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN, 2, o, 0.5f + rnd.nextFloat() * 0.8f, 1f, new Quaternionf());
            }
        }
    }

    private void animate() {
        float grow = Math.min(1f, t / 100f);
        if (t > END - 100) grow = Math.max(0f, (END - t) / 100f);
        for (Part p : parts) {
            Quaternionf spin = new Quaternionf().rotateY(t * (p.kind == 2 ? 0.02f : 0.06f));
            if (p.kind == 1) spin = new Quaternionf().rotateY((float) Math.sin(t * 0.03) * 0.5f);
            Vector3f pos = spin.transform(p.offset.toVector3f()).mul(grow);
            if (p.kind == 2) pos.y += (float) Math.sin(t * 0.08 + p.offset.getX()) * 0.3f;
            Quaternionf rot = new Quaternionf(spin).mul(p.rot);
            Vector3f scale = new Vector3f(p.size, p.size, p.size * p.stretch * (p.kind == 1 ? 1.1f / 1f : 1f)).mul(grow);
            if (p.kind == 1) scale = new Vector3f(p.size, p.size, p.size * 4.2f).mul(grow);
            // um die eigene Mitte drehen
            Vector3f half = rot.transform(new Vector3f(scale).mul(0.5f));
            p.d.setInterpolationDelay(0);
            p.d.setTransformation(new Transformation(pos.sub(half), rot, scale, new Quaternionf()));
        }
    }

    void tick() {
        if (!running) return;
        t++;
        World w = center.getWorld();
        w.setTime(18000); // keine Zeit mehr
        if (t % 2 == 0) animate();
        w.spawnParticle(Particle.PORTAL, center, 80, 1, 1, 1, 4, null, true);
        if (t < WATCH) {
            for (Player p : w.getPlayers()) if (modes.containsKey(p.getUniqueId())) {
                if (p.getSpectatorTarget() != camera) p.setSpectatorTarget(camera);
                p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 40, 0, false, false));
            }
        } else {
            if (t == WATCH) release(w);
            if (t < END - 100) suckBlocks();
            pullEntities(w);
        }
        for (Iterator<Flying> it = flying.iterator(); it.hasNext(); ) {
            Flying f = it.next();
            Vector to = center.toVector().subtract(f.d().getLocation().toVector());
            if (++f.age()[0] > 100 || to.length() < 2) { f.d().remove(); it.remove(); continue; }
            double speed = 0.15 + f.age()[0] * 0.02;
            f.d().teleport(f.d().getLocation().add(to.normalize().multiply(speed)));
        }
        if (t % 60 == 0) w.playSound(center, Sound.BLOCK_PORTAL_AMBIENT, 10f, 0.5f);
        if (t >= END) stop();
    }

    private void release(World w) {
        for (Player p : w.getPlayers()) {
            if (!modes.containsKey(p.getUniqueId())) continue;
            p.setSpectatorTarget(null);
            p.setGameMode(GameMode.ADVENTURE);
            p.removePotionEffect(PotionEffectType.DARKNESS);
            Location l = camera.getLocation();
            p.teleport(l.add(Math.random() * 10 - 5, 0, Math.random() * 6 - 3));
        }
    }

    private void suckBlocks() {
        int budget = plugin.getConfig().getInt("schwarzes-loch.bloecke-pro-tick", 60);
        int done = 0;
        for (int scanned = 0; scanned < 6000 && done < budget && cursor < offsets.size(); scanned++) {
            int[] o = offsets.get(cursor++);
            int y = center.getBlockY() + o[1];
            World w = center.getWorld();
            if (y < w.getMinHeight() || y >= w.getMaxHeight()) continue;
            Block b = w.getBlockAt(center.getBlockX() + o[0], y, center.getBlockZ() + o[2]);
            Material m = b.getType();
            // Kisten, Bedrock usw. bleiben heil
            if (m.isAir() || m.getHardness() < 0 || b.getState() instanceof TileState) continue;
            BlockData data = b.getBlockData();
            removed.put(b, data);
            b.setType(Material.AIR, false);
            done++;
            if (done % 4 == 0 && flying.size() < 350) {
                BlockDisplay d = w.spawn(b.getLocation(), BlockDisplay.class, x -> {
                    x.setBlock(data); x.setTeleportDuration(2); x.setPersistent(false);
                });
                flying.add(new Flying(d, new int[1]));
            }
        }
    }

    private void pullEntities(World w) {
        double strength = Math.min(1.0, 0.1 + (t - WATCH) / 400.0);
        for (Entity en : w.getEntities()) {
            if (!(en instanceof Player || en instanceof Mob || en instanceof Item)) continue;
            if (en instanceof Player p && !modes.containsKey(p.getUniqueId())) continue;
            if (en.isDead()) continue;
            if (!(en instanceof Player) && en.getLocation().distanceSquared(center) > radius * radius) continue;
            Vector to = center.toVector().subtract(en.getLocation().toVector());
            if (to.length() < 2.5) {
                if (en instanceof Player p) p.setHealth(0);
                else en.remove();
                continue;
            }
            en.setVelocity(to.normalize().multiply(strength));
            en.setFallDistance(0);
        }
    }

    private void restoreMode(Player p) {
        GameMode g = modes.remove(p.getUniqueId());
        if (g == null) return;
        if (p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
        p.setGameMode(g);
        p.removePotionEffect(PotionEffectType.DARKNESS);
    }

    void stop() {
        if (!running) return;
        running = false;
        parts.forEach(p -> p.d.remove());
        parts.clear();
        flying.forEach(f -> f.d().remove());
        flying.clear();
        if (camera != null) camera.remove();
        if (plugin.getConfig().getBoolean("schwarzes-loch.welt-wiederherstellen", true))
            removed.forEach((b, data) -> b.setBlockData(data, false));
        removed.clear();
        center.getWorld().setTime(oldTime);
        for (Player p : Bukkit.getOnlinePlayers()) if (!p.isDead()) restoreMode(p);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (!running || !modes.containsKey(e.getEntity().getUniqueId())) return;
        e.setKeepInventory(true); // niemand verliert seine Items
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
        e.deathMessage(Component.text(e.getEntity().getName() + " wurde vom Schwarzen Loch verschlungen"));
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        plugin.getServer().getScheduler().runTask(plugin, () -> restoreMode(e.getPlayer()));
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) { // kein Ersticken/Fallschaden waehrend des Sogs
        if (running && e.getEntity() instanceof Player p && modes.containsKey(p.getUniqueId())
            && (e.getCause() == EntityDamageEvent.DamageCause.FALL || e.getCause() == EntityDamageEvent.DamageCause.SUFFOCATION))
            e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { restoreMode(e.getPlayer()); }
}
