package de.teamler;

import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class Weapons implements Listener {
    private static final int BACK = 3, ULT_SWORDS = 54;

    private static final class State {
        final List<ItemDisplay> back = new ArrayList<>();
        int energy, ultTicks, clickLock;
        boolean ult;
        LivingEntity target;
    }
    private record Flight(ItemDisplay sword, Player owner, LivingEntity target, double damage, int[] age) {}

    private final Teamler plugin;
    private final Map<UUID, State> states = new HashMap<>();
    private final List<Flight> flights = new ArrayList<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private int ticks;

    Weapons(Teamler plugin) { this.plugin = plugin; }

    /** Leer = jeder darf die OP-Waffe benutzen. */
    private boolean owner(Player p) {
        String name = plugin.getConfig().getString("op-waffe-besitzer", "");
        return name.isBlank() || name.equalsIgnoreCase(p.getName());
    }

    /** Lila Leucht-Umriss ueber ein Scoreboard-Team. */
    private void purpleGlow(Player p) {
        var board = Bukkit.getScoreboardManager().getMainScoreboard();
        var team = board.getTeam("teamler_lila");
        if (team == null) team = board.registerNewTeam("teamler_lila");
        team.color(net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE);
        team.addEntry(p.getName());
        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 600, 0));
    }

    private State state(Player p) { return states.computeIfAbsent(p.getUniqueId(), k -> new State()); }

    private ItemDisplay sword(Location at) {
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        return l.getWorld().spawn(l, ItemDisplay.class, d -> {
            d.setItemStack(Items.weapon(Items.SPECIAL));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setPersistent(false);
        });
    }

    /** Klinge (Y-Achse des Modells) in Richtung dir drehen. */
    private void point(ItemDisplay d, Vector dir, float scale) {
        Vector3f v = dir.clone().normalize().toVector3f();
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateTo(new Vector3f(0, 1, 0), v),
            new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    /** Platz Nummer i im Faecher hinter dem Spieler. */
    private Location slot(Player p, int i, int total) {
        Vector f = p.getLocation().getDirection().setY(0);
        if (f.lengthSquared() < 0.01) f = new Vector(0, 0, 1);
        f.normalize();
        Vector side = new Vector(-f.getZ(), 0, f.getX());
        int perRow = total > BACK ? 18 : BACK;
        int row = i / perRow;
        double angle = Math.PI * ((i % perRow) + 0.5) / perRow;
        double r = total > BACK ? 2.5 + row * 1.2 : 1.3;
        return p.getLocation().add(0, 1.2 + Math.sin(angle) * r, 0)
            .add(side.multiply(Math.cos(angle) * r)).subtract(f.multiply(0.8));
    }

    private LivingEntity aim(Player p) {
        RayTraceResult r = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 60, 0.8,
            e -> e instanceof LivingEntity && e != p && !(e instanceof ArmorStand)
                && !(e instanceof Player o && o.getGameMode() == GameMode.SPECTATOR));
        return r == null ? null : (LivingEntity) r.getHitEntity();
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() == Action.PHYSICAL) return;
        Player p = e.getPlayer();
        String id = Items.id(e.getItem());
        if (id == null || id.equals(Items.HOLE) || id.equals("Bogen")) return;
        boolean right = e.getAction().isRightClick();
        if (id.equals(Items.SPECIAL)) {
            if (!owner(p)) { e.setCancelled(true); p.sendActionBar(Component.text("Diese Waffe geh\u00f6rt jemand anderem")); return; }
            State s = state(p);
            if (s.ult) { // ein Klick waehlt das Ziel
                e.setCancelled(true);
                LivingEntity t = aim(p);
                if (t != null) { s.target = t; p.sendActionBar(Component.text("Ziel erfasst!")); }
            } else if (right) {
                e.setCancelled(true);
                if (s.clickLock > 0) return;
                s.clickLock = 10;
                if (p.isSneaking()) startUlt(p, s);
                else {
                    LivingEntity t = aim(p);
                    if (t == null) p.sendActionBar(Component.text("Kein Ziel anvisiert"));
                    else launch(p, slot(p, 1, BACK), t, 14);
                }
            }
        } else if (right) {
            e.setCancelled(true);
            ability(p, id);
        }
    }

    private void startUlt(Player p, State s) {
        if (s.energy < 100) { p.sendActionBar(Component.text("Energie: " + s.energy + "%")); return; }
        s.energy = 0;
        s.ult = true;
        s.ultTicks = 0;
        s.target = null;
        s.back.forEach(Entity::remove);
        s.back.clear();
        p.setVelocity(new Vector(0, 1.1, 0));
        purpleGlow(p);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1f);
    }

    private void endUlt(Player p, State s) {
        s.ult = false;
        s.target = null;
        s.back.forEach(Entity::remove);
        s.back.clear();
        p.setGravity(true);
        p.removePotionEffect(PotionEffectType.GLOWING);
        var team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("teamler_lila");
        if (team != null) team.removeEntry(p.getName());
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0));
    }

    private void launch(Player p, Location from, LivingEntity t, double damage) {
        ItemDisplay d = sword(from);
        flights.add(new Flight(d, p, t, damage, new int[1]));
        p.getWorld().playSound(from, Sound.ITEM_TRIDENT_THROW, 1f, 1.4f);
    }

    void tick() {
        ticks++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean holds = owner(p) && Items.SPECIAL.equals(Items.id(p.getInventory().getItemInMainHand()));
            State s = states.get(p.getUniqueId());
            if (s == null && !holds) continue;
            s = state(p);
            if (s.clickLock > 0) s.clickLock--;
            if (s.ult) tickUlt(p, s);
            else if (holds) {
                while (s.back.size() < BACK) s.back.add(sword(slot(p, s.back.size(), BACK)));
                for (int i = 0; i < s.back.size(); i++) {
                    s.back.get(i).teleport(flat(slot(p, i, BACK)));
                    point(s.back.get(i), new Vector(0, -1, 0), 1.2f);
                }
                if (ticks % 10 == 0) p.sendActionBar(Component.text("D\u00e4monen-Energie: " + s.energy + "%"
                    + (s.energy >= 100 ? "  |  Schleichen + Rechtsklick = ULTIMATE" : "")));
            } else {
                s.back.forEach(Entity::remove);
                s.back.clear();
            }
        }
        for (Iterator<Flight> it = flights.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            ItemDisplay d = f.sword();
            if (!d.isValid() || f.target().isDead() || !f.target().isValid()
                || d.getWorld() != f.target().getWorld() || ++f.age()[0] > 100) {
                d.remove();
                it.remove();
                continue;
            }
            Vector to = f.target().getLocation().add(0, f.target().getHeight() / 2, 0).toVector()
                .subtract(d.getLocation().toVector());
            if (to.length() < 1.8) {
                f.target().setNoDamageTicks(0);
                f.target().damage(f.damage(), f.owner());
                d.getWorld().spawnParticle(Particle.EXPLOSION, d.getLocation(), 1);
                d.remove();
                it.remove();
                continue;
            }
            point(d, to, 1.6f);
            d.teleport(flat(d.getLocation().add(to.normalize().multiply(1.6))));
            d.getWorld().spawnParticle(Particle.DUST, d.getLocation(), 8, 0.15, 0.15, 0.15,
                new Particle.DustOptions(Color.fromRGB(230, 60, 255), 1.3f));
        }
    }

    private void tickUlt(Player p, State s) {
        s.ultTicks++;
        if (s.ultTicks == 15) p.setGravity(false);
        if (s.ultTicks >= 15 && s.ultTicks < 400) p.setVelocity(new Vector(0, 0, 0));
        Color c = ticks % 10 < 5 ? Color.fromRGB(255, 70, 210) : Color.fromRGB(160, 40, 255);
        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 25, 0.6, 1, 0.6, new Particle.DustOptions(c, 1.6f));
        // Schwerter erscheinen
        if (s.target == null && s.back.size() < ULT_SWORDS && s.ultTicks > 15) {
            for (int n = 0; n < 3 && s.back.size() < ULT_SWORDS; n++) {
                Location l = slot(p, s.back.size(), ULT_SWORDS);
                ItemDisplay d = sword(l);
                point(d, p.getLocation().getDirection(), 1.3f);
                s.back.add(d);
            }
        }
        // nacheinander abschiessen
        if (s.target != null && ticks % 2 == 0 && !s.back.isEmpty()) {
            ItemDisplay d = s.back.remove(s.back.size() - 1);
            if (s.target.isValid() && !s.target.isDead()) launch(p, d.getLocation(), s.target, 6);
            else s.target = null;
            d.remove();
        }
        if (s.back.isEmpty() && s.target != null || s.ultTicks >= 400) endUlt(p, s);
    }

    private static Location flat(Location l) { l.setYaw(0); l.setPitch(0); return l; }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && e.getEntity() instanceof LivingEntity
            && Items.SPECIAL.equals(Items.id(p.getInventory().getItemInMainHand()))) {
            State s = state(p);
            if (!s.ult) s.energy = Math.min(100, s.energy + 10);
        }
    }

    // ---- Faehigkeiten aller anderen Waffen ----
    private void ability(Player p, String id) {
        String key = p.getUniqueId() + id;
        long now = System.currentTimeMillis();
        if (now < cooldowns.getOrDefault(key, 0L)) { p.sendActionBar(Component.text("Abklingzeit...")); return; }
        cooldowns.put(key, now + 8000);
        Location at = p.getLocation().add(p.getLocation().getDirection().multiply(4)).add(0, 1, 0);
        Particle particle = Particle.SWEEP_ATTACK;
        PotionEffectType effect = null;
        int fire = 0;
        if (has(id, "Frost", "Winter", "Azure", "Ice", "Ocean", "Aquantic")) { particle = Particle.SNOWFLAKE; effect = PotionEffectType.SLOWNESS; }
        else if (has(id, "Phoenix", "Crimson", "Flamberge", "Solstice", "Vaelith", "Ember", "Molten", "Flame", "Brimstone", "Sunbreak")) { particle = Particle.FLAME; fire = 100; }
        else if (has(id, "Demon", "Void", "Revenant", "Calamity", "Nocturne", "Gloom", "Soul", "Death", "Dark", "Abominable", "Sculk", "Bloody", "Wraith", "Vampiric")) { particle = Particle.SOUL_FIRE_FLAME; effect = PotionEffectType.WITHER; }
        else if (has(id, "Nature", "Viridian", "Emerald", "Spider", "Floral", "Forest", "Tree", "Bramble", "Jade", "Acid", "Plague", "Terra")) { particle = Particle.HAPPY_VILLAGER; effect = PotionEffectType.POISON; }
        else if (has(id, "Amethyst", "Moon", "Oculus", "Heavenly", "Divine", "Astral", "Star", "Mystical", "Arcan", "Chrono")) { particle = Particle.END_ROD; effect = PotionEffectType.LEVITATION; }
        p.getWorld().spawnParticle(particle, at, 150, 2, 1, 2, 0.05);
        p.getWorld().playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
        for (Entity en : p.getWorld().getNearbyEntities(at, 4, 2.5, 4)) {
            if (en == p || !(en instanceof LivingEntity t) || en instanceof ArmorStand) continue;
            t.damage(8, p);
            if (effect != null) t.addPotionEffect(new PotionEffect(effect, 60, 1));
            if (fire > 0) t.setFireTicks(fire);
            if (effect == null && fire == 0) t.setVelocity(new Vector(0, 0.8, 0));
        }
    }

    private static boolean has(String id, String... parts) {
        for (String s : parts) if (id.toLowerCase().contains(s.toLowerCase())) return true;
        return false;
    }

    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (!"Bogen".equals(Items.id(e.getBow()))) return;
        Entity arrow = e.getProjectile();
        arrow.setGlowing(true);
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            if (!arrow.isValid() || arrow.isOnGround()) { task.cancel(); return; }
            arrow.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, arrow.getLocation(), 6, 0.1, 0.1, 0.1, 0.01);
        }, 1, 1);
    }

    private void cleanup(Player p) {
        State s = states.remove(p.getUniqueId());
        if (s == null) return;
        if (s.ult) endUlt(p, s);
        s.back.forEach(Entity::remove);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { cleanup(e.getPlayer()); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { cleanup(e.getEntity()); }

    void stopAll() {
        Bukkit.getOnlinePlayers().forEach(this::cleanup);
        flights.forEach(f -> f.sword().remove());
        flights.clear();
    }
}
