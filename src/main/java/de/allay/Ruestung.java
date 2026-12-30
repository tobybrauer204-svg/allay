package de.allay;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/** Meldungen für Mace/Rüstung und das Götter-Ritual bei voller Rüstung. */
public class Ruestung implements Listener {
    private static final Map<String, String> NAMEN = Map.of(
            "helm", "den Allay-Helm", "chest", "die Allay-Brustplatte", "legs", "die Allay-Hose",
            "boots", "die Allay-Stiefel", "godmace", "die Allay-Mace");

    private final AllayPlugin plugin;
    private final Map<UUID, BossRitual> laufend = new HashMap<>();
    private final Map<String, Long> gemeldet = new HashMap<>();
    private final NamespacedKey marke;

    private static final class BossRitual { org.bukkit.scheduler.BukkitTask task; boolean flugVorher; }

    Ruestung(AllayPlugin plugin) { this.plugin = plugin; marke = new NamespacedKey(plugin, "schwebt"); }

    boolean imRitual(Player p) { return laufend.containsKey(p.getUniqueId()); }

    private String id(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        return s.getItemMeta().getPersistentDataContainer().get(plugin.gearKey, PersistentDataType.STRING);
    }

    private void melden(Player p, String text) {
        Bukkit.broadcast(Msg.p(Msg.name(plugin, p).append(Component.text(text, NamedTextColor.BLUE))));
    }

    void tick(Player p) {
        if (p.isDead() || plugin.vanish.aktiv(p.getUniqueId())) return;
        String uuid = p.getUniqueId().toString();

        // Neu erhaltene Teile ansagen
        Set<String> jetzt = new HashSet<>();
        List<ItemStack> alles = new ArrayList<>(Arrays.asList(p.getInventory().getContents()));
        alles.add(p.getItemOnCursor());
        for (ItemStack s : alles) {
            String id = id(s);
            if (id != null && NAMEN.containsKey(id)) jetzt.add(id);
        }
        Set<String> vorher = new HashSet<>(plugin.data.getStringList("hat." + uuid));
        if (!jetzt.equals(vorher)) {
            for (String id : jetzt) {
                // nicht bei jedem Hin- und Herlegen neu melden
                if (!vorher.contains(id) && gemeldet.getOrDefault(uuid + id, 0L) < System.currentTimeMillis()) {
                    gemeldet.put(uuid + id, System.currentTimeMillis() + 300_000L);
                    melden(p, " hat " + NAMEN.get(id) + "!");
                }
            }
            plugin.data.set("hat." + uuid, new ArrayList<>(jetzt));
            plugin.save();
        }

        // Volle Rüstung angelegt?
        var inv = p.getInventory();
        boolean voll = "helm".equals(id(inv.getHelmet())) && "chest".equals(id(inv.getChestplate()))
                && "legs".equals(id(inv.getLeggings())) && "boots".equals(id(inv.getBoots()));
        if (voll == plugin.data.getBoolean("vollset." + uuid)) return;
        plugin.data.set("vollset." + uuid, voll ? true : null);
        plugin.save();
        if (!voll || imRitual(p) || p.getGameMode() == GameMode.SPECTATOR) return;
        melden(p, " trägt die volle Allay-Rüstung!");
        if (gemeldet.getOrDefault(uuid + "ritual", 0L) > System.currentTimeMillis()) return;
        gemeldet.put(uuid + "ritual", System.currentTimeMillis()
                + plugin.getConfig().getInt("ruestung-ritual-cooldown", 60) * 1000L);
        ritual(p);
    }

    private Waffen.Element element(Player p) {
        String team = plugin.teams.team(p);
        for (Waffen.Element e : Waffen.Element.values()) if (e.team.equals(team)) return e;
        return null;
    }

    // Blitz-Team bekommt Blitze, alle anderen Säulen aus ihrem Element
    private void einschlag(Location at, Waffen.Element el, Particle partikel) {
        if (el == Waffen.Element.BLITZ) at.getWorld().strikeLightningEffect(at);
        else at.getWorld().playSound(at, el == null ? Sound.BLOCK_BEACON_ACTIVATE : el.sound, 1f, 1f);
        for (double y = 0; y <= 4; y += 0.25)
            at.getWorld().spawnParticle(partikel, at.clone().add(0, y, 0), 4, 0.15, 0.1, 0.15, 0.01);
    }

    private void ritual(Player p) {
        Waffen.Element el = element(p);
        Particle partikel = el == null ? Particle.END_ROD : el.partikel;
        BossRitual r = new BossRitual();
        r.flugVorher = p.getAllowFlight();
        laufend.put(p.getUniqueId(), r);
        p.leaveVehicle();
        p.setGliding(false);
        p.setGravity(false);
        // verhindert den Kick wegen "Fliegen"
        p.setAllowFlight(true);
        p.getPersistentDataContainer().set(marke, PersistentDataType.BOOLEAN, r.flugVorher);
        p.showTitle(Title.title(Component.text("ERWACHEN", el == null ? NamedTextColor.AQUA : el.farbe),
                Component.text("Die Macht der Allay-Rüstung")));
        Effekte.alle(Sound.ENTITY_WARDEN_EMERGE, 1.4f);
        Location boden = p.getLocation();
        int[] t = {0};
        r.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int n = t[0]++;
            if (n < 110) {
                // 1,5s aufsteigen, dann schweben
                p.setVelocity(new Vector(0, n < 30 ? 0.2 : 0, 0));
                double w = n * 0.25;
                for (int i = 0; i < 4; i++) {
                    double a = w + i * Math.PI / 2;
                    p.getWorld().spawnParticle(partikel, p.getLocation().add(Math.cos(a) * 1.5, 1, Math.sin(a) * 1.5), 2, 0, 0, 0, 0);
                    p.getWorld().spawnParticle(partikel, boden.clone().add(Math.cos(a / 2) * 10, 0.3, Math.sin(a / 2) * 10), 5, 0.2, 0.1, 0.2, 0.01);
                }
                if (n % 10 == 0) {
                    Effekte.ring(boden, partikel, 10);
                    Effekte.ring(boden, Particle.ENCHANT, 5);
                }
                // 8 Einschläge nacheinander rund im Kreis
                if (n >= 30 && n % 10 == 0) {
                    double a = (n / 10 - 3) * Math.PI / 4;
                    einschlag(boden.clone().add(Math.cos(a) * 10, 0, Math.sin(a) * 10), el, partikel);
                }
                return;
            }
            if (n == 110) p.setAllowFlight(r.flugVorher);
            if (n == 110) p.setFlying(false);
            p.setGravity(true);
            if (n < 150 && !p.isOnGround() && !p.isInWater()) {
                p.setVelocity(new Vector(0, -2.5, 0));
                return;
            }
            aufprall(p, el, partikel);
        }, 0L, 1L);
    }

    private void aufprall(Player p, Waffen.Element el, Particle partikel) {
        beenden(p);
        Location at = p.getLocation();
        // nur Effekt und Schaden, keine Blöcke werden zerstört
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 8, 4, 0.5, 4, 0);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.6f);
        at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 3f, 0.6f);
        for (int radius = 2; radius <= 10; radius += 2) Effekte.ring(at, partikel, radius);
        double schaden = plugin.getConfig().getDouble("ruestung-explosion-schaden", 8);
        for (LivingEntity t : plugin.waffen.gegner(p, at, 10)) {
            plugin.mace.faehigkeit = true;
            if (schaden > 0) t.damage(schaden, p);
            plugin.mace.faehigkeit = false;
            Vector weg = t.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (weg.lengthSquared() > 0.01) t.setVelocity(weg.normalize().multiply(1.2).setY(0.6));
        }
        // jetzt aktivieren sich die Fähigkeiten
        plugin.gear.tick(p);
        p.setHealth(p.getAttribute(Attribute.MAX_HEALTH).getValue());
        p.sendMessage(Msg.p(Component.text("Deine Rüstung ist erwacht!", NamedTextColor.BLUE)));
    }

    private void beenden(Player p) {
        BossRitual r = laufend.remove(p.getUniqueId());
        if (r == null) return;
        r.task.cancel();
        p.setGravity(true);
        p.setFallDistance(0);
        p.setAllowFlight(r.flugVorher);
        p.getPersistentDataContainer().remove(marke);
    }

    void herunterfahren() {
        for (Player p : Bukkit.getOnlinePlayers()) beenden(p);
    }

    @EventHandler public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && imRitual(p)) e.setCancelled(true);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { beenden(e.getPlayer()); }

    // Falls der Server mitten im Ritual abgestürzt ist
    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Boolean flug = p.getPersistentDataContainer().get(marke, PersistentDataType.BOOLEAN);
        if (flug == null) return;
        p.setGravity(true);
        p.setAllowFlight(flug);
        p.getPersistentDataContainer().remove(marke);
    }
}
