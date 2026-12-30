package de.allay;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Die 60 Waffen aus "Blades of War 2" mit Menü und Fähigkeiten. */
public class Waffen implements Listener {
    enum Element {
        FEUER("feuer", "Feuer", NamedTextColor.RED, Particle.FLAME, Material.BLAZE_POWDER, Sound.ITEM_FIRECHARGE_USE),
        EIS("eis", "Eis", NamedTextColor.AQUA, Particle.SNOWFLAKE, Material.BLUE_ICE, Sound.BLOCK_GLASS_BREAK),
        BLITZ("blitz", "Blitz", NamedTextColor.YELLOW, Particle.ELECTRIC_SPARK, Material.LIGHTNING_ROD, Sound.ENTITY_LIGHTNING_BOLT_IMPACT),
        LUFT("wind", "Luft", NamedTextColor.WHITE, Particle.CLOUD, Material.FEATHER, Sound.ENTITY_BREEZE_SHOOT),
        SCHATTEN("schatten", "Schatten", NamedTextColor.DARK_PURPLE, Particle.SQUID_INK, Material.ENDER_PEARL, Sound.ENTITY_WARDEN_SONIC_BOOM),
        NATUR("natur", "Natur", NamedTextColor.GREEN, Particle.HAPPY_VILLAGER, Material.OAK_SAPLING, Sound.BLOCK_GRASS_BREAK);

        final String team, titel; final NamedTextColor farbe; final Particle partikel; final Material icon; final Sound sound;
        Element(String team, String titel, NamedTextColor farbe, Particle partikel, Material icon, Sound sound) {
            this.team = team; this.titel = titel; this.farbe = farbe; this.partikel = partikel; this.icon = icon; this.sound = sound;
        }
    }

    enum Form {
        STRAHL("Strahl", "Schießt einen Strahl geradeaus"), WELLE("Welle", "Kegel nach vorne"),
        NOVA("Nova", "Explosion rund um dich"), ANSTURM("Ansturm", "Stürmt nach vorne durch Gegner"),
        METEOR("Einschlag", "Einschlag am anvisierten Punkt"), FELD("Feld", "5s Schadensfeld am Zielpunkt"),
        SPRUNG("Sprung", "Sprung nach vorne mit Aufprall"), SOG("Sog", "Zieht Gegner zum Zielpunkt"),
        AURA("Aura", "5s Schadensring um dich"), KETTE("Kette", "Springt von Gegner zu Gegner"),
        OP("ULTIMATE", "");
        final String titel, text;
        Form(String titel, String text) { this.titel = titel; this.text = text; }
    }

    record Waffe(String id, String name, Material material, Element element, Form form, String faehigkeit) {
        boolean fern() { return material != Material.NETHERITE_SWORD; }
    }

    private static final List<Waffe> ALLE = new ArrayList<>();
    private static final Form[] NAH = {Form.STRAHL, Form.WELLE, Form.NOVA, Form.ANSTURM, Form.METEOR,
            Form.FELD, Form.SPRUNG, Form.SOG, Form.AURA, Form.KETTE};
    private static final Form[] FERN = {Form.METEOR, Form.FELD, Form.NOVA, Form.SOG, Form.KETTE};

    private static void op(Element e, String id, String name, String faehigkeit) {
        ALLE.add(new Waffe(id, name, Material.NETHERITE_SWORD, e, Form.OP, faehigkeit));
    }

    // Jede Waffe eines Elements bekommt eine andere Form
    private static void schwerter(Element e, String... paare) {
        for (int i = 0; i < paare.length; i += 2)
            ALLE.add(new Waffe(paare[i], paare[i + 1], Material.NETHERITE_SWORD, e, NAH[i / 2], e.titel + "-" + NAH[i / 2].titel));
    }

    private static void fern(Element e, int form, Material m, String id, String name) {
        ALLE.add(new Waffe(id, name, m, e, FERN[form], "Pfeil: " + e.titel + "-" + FERN[form].titel));
    }

    static {
        op(Element.FEUER, "devil_sword_dante_awakened", "Devil Sword Awakened", "Höllensturm");
        op(Element.EIS, "frostmorne", "Frostmorne", "Ewiger Winter");
        op(Element.BLITZ, "mjolnier", "Mjolnier", "Donnergott");
        op(Element.LUFT, "yamato", "Yamato", "Raumschnitt");
        op(Element.SCHATTEN, "demonking_longsword", "Demonking Longsword", "Schattenmonarch");
        op(Element.NATUR, "treeblade", "Ancient Terrablade", "Weltenbaum");
        schwerter(Element.FEUER, "flamatic_katana", "Flamatic Katana", "heatblade", "Heatblade", "heataxe", "Heataxe",
                "red_queen", "Red Queen", "devil_sword_dante", "Devil Sword Dante", "demonlord_greatsword", "Demonlord Greatsword",
                "dragonblade", "Dragonblade", "crimson_scythe", "Crimson Scythe", "kamish_wrath", "Kamish Wrath Alpha");
        schwerter(Element.EIS, "winter_fang", "Winter Fang", "royal_icicle", "Royal Icicle", "icekatana", "Icekatana",
                "aquatic_rage", "Aquatic Rage", "moonlight_refractor", "Moonlight Refractor", "dark_repulsor", "Dark Repulsor",
                "barukas_dagger", "Baruka's Dagger");
        schwerter(Element.BLITZ, "cyber_katana", "Cyber Katana", "murasama", "Murasama", "chromatic_katana", "Chromatic Katana",
                "excalibur", "Excalibur", "holy_spear", "Holy Spear", "kamish_wrath2", "Kamish Wrath Beta",
                "equilibriums_edge", "Equilibriums Edge");
        schwerter(Element.LUFT, "jade_tempest", "Jade Tempest", "noragami", "Noragami", "dragonbone_greatsword", "Dragonbone Greatsword",
                "elucidator", "Elucidator", "greataxe", "Greataxe", "scarlet_twins", "Scarlet Twins",
                "scarlet_piercer", "Scarlet Piercer");
        schwerter(Element.SCHATTEN, "demonking_dagger", "Demonking Dagger", "abyssal_watcher", "Abyssal Watcher",
                "death_knight_spear", "Death Knight Spear", "demonic_katana", "Demonic Katana", "knight_killer", "Knight Killer",
                "scarlet_edge", "Scarlet Edge", "creation_weaver", "Creation Weaver", "bloody_lance", "Bloody Lance");
        schwerter(Element.NATUR, "thorned_blade", "Thorned Blade", "venom_fang_new", "Venom Fang", "parasite", "Alphamorph",
                "loving_spirit", "Loving Spirit", "malenia", "Hand of Malenia", "awakened_kasakas_fang", "Awakened Kasaka's Fang",
                "godskin_stitcher", "Godskin Stitcher", "orc_slayer", "Orc Slayer");
        fern(Element.LUFT, 0, Material.BOW, "angelic_bow", "Angelic Bow");
        fern(Element.FEUER, 1, Material.BOW, "demonic_bow", "Demonic Bow");
        fern(Element.SCHATTEN, 3, Material.BOW, "corrupted_bow", "Corrupted Bow");
        fern(Element.FEUER, 2, Material.CROSSBOW, "blazing_tales", "Blazing Tales");
        fern(Element.SCHATTEN, 4, Material.CROSSBOW, "crimson_codex", "Crimson Codex");
        fern(Element.NATUR, 1, Material.CROSSBOW, "creeping_tales", "Creeping Tales");
        fern(Element.BLITZ, 4, Material.CROSSBOW, "majestica", "Majestica");
        fern(Element.EIS, 2, Material.CROSSBOW, "blades_of_war", "Blades of War");
    }

    private final AllayPlugin plugin;
    private final NamespacedKey key;
    private final Map<String, Long> cooldown = new HashMap<>();

    Waffen(AllayPlugin plugin) { this.plugin = plugin; key = new NamespacedKey(plugin, "waffe"); }

    private static Component text(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    ItemStack item(Waffe w) {
        ItemStack item = new ItemStack(w.material());
        var meta = item.getItemMeta();
        meta.displayName(text(w.name(), w.element().farbe));
        List<Component> lore = new ArrayList<>();
        lore.add(text("Element: " + w.element().titel, w.element().farbe));
        if (w.form() == Form.OP) lore.add(text("★ OP-WAFFE ★", NamedTextColor.GOLD));
        lore.add(text((w.fern() ? "" : "Rechtsklick: ") + w.faehigkeit(), NamedTextColor.GRAY));
        if (w.form() != Form.OP) lore.add(text(w.form().text, NamedTextColor.DARK_GRAY));
        meta.lore(lore);
        meta.setUnbreakable(true);
        if (w.material() == Material.NETHERITE_SWORD) meta.addEnchant(Enchantment.SHARPNESS, w.form() == Form.OP ? 6 : 5, true);
        else if (w.material() == Material.BOW) meta.addEnchant(Enchantment.POWER, 5, true);
        else meta.addEnchant(Enchantment.QUICK_CHARGE, 2, true);
        meta.setEnchantmentGlintOverride(false);
        meta.setItemModel(new NamespacedKey("allay", "w_" + w.id()));
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, w.id());
        item.setItemMeta(meta);
        return item;
    }

    private static Waffe finde(String id) {
        return ALLE.stream().filter(w -> w.id().equals(id)).findFirst().orElse(null);
    }

    private Waffe von(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : finde(id);
    }

    // ---- Auslösen ----

    private boolean bereit(Player p, Waffe w) {
        if (plugin.getConfig().getBoolean("waffen-nur-eigenes-team", true) && !plugin.teams.darf(p, w.element().team)) {
            p.sendActionBar(Msg.p(text("Nur Team " + w.element().titel + " kann diese Fähigkeit nutzen.", NamedTextColor.RED)));
            return false;
        }
        String k = p.getUniqueId() + ":" + w.id();
        long rest = cooldown.getOrDefault(k, 0L) - System.currentTimeMillis();
        if (rest > 0) {
            p.sendMessage(Msg.p(text("Noch " + (rest / 1000 + 1) + "s warten.", NamedTextColor.GRAY)));
            return false;
        }
        int sekunden = w.form() == Form.OP ? plugin.getConfig().getInt("waffen-cooldown-op", 60)
                : plugin.getConfig().getInt("waffen-cooldown-normal", 12);
        cooldown.put(k, System.currentTimeMillis() + sekunden * 1000L);
        return true;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        // Kisten, Türen usw. normal benutzen
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && !e.getPlayer().isSneaking()) return;
        Waffe w = von(e.getItem());
        Player p = e.getPlayer();
        if (w == null || w.fern() || !bereit(p, w)) return;
        p.getWorld().playSound(p.getLocation(), w.element().sound, 1f, 1f);
        if (w.form() == Form.OP) ultimate(p, w.element()); else nahkampf(p, w.element(), w.form());
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Waffe w = von(e.getBow());
        // Im Cooldown fliegt ein normaler Pfeil
        if (w == null || !bereit(p, w)) return;
        e.getProjectile().getPersistentDataContainer().set(key, PersistentDataType.STRING, w.id());
    }

    @EventHandler
    public void onArrow(ProjectileHitEvent e) {
        String id = e.getEntity().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (id == null || !(e.getEntity().getShooter() instanceof Player p)) return;
        e.getEntity().getPersistentDataContainer().remove(key);
        Waffe w = finde(id);
        if (w == null) return;
        Location ziel = e.getEntity().getLocation();
        ziel.getWorld().playSound(ziel, w.element().sound, 1f, 1f);
        amPunkt(p, w.element(), w.form(), ziel);
    }

    // ---- Fähigkeiten ----

    List<LivingEntity> gegner(Player p, Location mitte, double radius) {
        List<LivingEntity> liste = new ArrayList<>();
        String team = plugin.teams.team(p);
        for (LivingEntity t : mitte.getWorld().getNearbyLivingEntities(mitte, radius)) {
            if (t.equals(p) || t instanceof ArmorStand || t.isDead()) continue;
            if (t instanceof Player v && plugin.vanish.aktiv(v.getUniqueId())) continue;
            if (t instanceof Tameable zahm && p.equals(zahm.getOwner())) continue;
            if (t instanceof Player o && (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR
                    || (team != null && team.equals(plugin.teams.team(o))))) continue;
            liste.add(t);
        }
        return liste;
    }

    private void treffer(Player p, LivingEntity t, Element el, double schaden) {
        plugin.mace.faehigkeit = true;
        t.damage(schaden, p);
        plugin.mace.faehigkeit = false;
        Effekte.wolke(t.getLocation(), el.partikel, 25);
        switch (el) {
            case FEUER -> t.setFireTicks(100);
            case EIS -> { effekt(t, PotionEffectType.SLOWNESS, 4, 2); t.setFreezeTicks(200); }
            case BLITZ -> { t.getWorld().strikeLightningEffect(t.getLocation()); effekt(t, PotionEffectType.GLOWING, 4, 0); }
            case LUFT -> t.setVelocity(new Vector(0, 0.9, 0));
            case SCHATTEN -> { effekt(t, PotionEffectType.DARKNESS, 4, 0); effekt(t, PotionEffectType.WITHER, 3, 0); }
            case NATUR -> { effekt(t, PotionEffectType.POISON, 4, 1); p.heal(2); }
        }
    }

    private void flaeche(Player p, Element el, Location mitte, double radius, double schaden) {
        Effekte.ring(mitte, el.partikel, radius);
        for (LivingEntity t : gegner(p, mitte, radius)) treffer(p, t, el, schaden);
    }

    private static void effekt(LivingEntity e, PotionEffectType type, int sekunden, int stufe) {
        e.addPotionEffect(new PotionEffect(type, sekunden * 20, stufe));
    }

    // Führt etwas mehrmals aus, solange der Spieler lebt
    private void wiederholen(Player p, int mal, long abstand, java.util.function.IntConsumer was) {
        int[] i = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!p.isOnline() || p.isDead() || i[0] >= mal) { task.cancel(); return; }
            was.accept(i[0]++);
        }, 0L, abstand);
    }

    private void spaeter(Player p, long ticks, Runnable was) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && !p.isDead()) was.run(); }, ticks);
    }

    private Location blickZiel(Player p, int weite) {
        var hit = p.rayTraceBlocks(weite);
        Vector punkt = hit != null ? hit.getHitPosition()
                : p.getEyeLocation().add(p.getLocation().getDirection().multiply(weite)).toVector();
        return punkt.toLocation(p.getWorld());
    }

    private double normal() { return plugin.getConfig().getDouble("waffen-schaden-normal", 6); }

    private void nahkampf(Player p, Element el, Form form) {
        double s = normal();
        Vector blick = p.getLocation().getDirection();
        switch (form) {
            case STRAHL -> {
                Set<LivingEntity> schon = new HashSet<>();
                for (int i = 1; i <= 16; i++) {
                    Location l = p.getEyeLocation().add(blick.clone().multiply(i));
                    if (l.getBlock().getType().isOccluding()) break;
                    l.getWorld().spawnParticle(el.partikel, l, 6, 0.1, 0.1, 0.1, 0.01);
                    for (LivingEntity t : gegner(p, l, 1.2)) if (schon.add(t)) treffer(p, t, el, s);
                }
            }
            case WELLE -> {
                for (LivingEntity t : gegner(p, p.getLocation(), 8)) {
                    Vector hin = t.getLocation().toVector().subtract(p.getLocation().toVector());
                    if (hin.lengthSquared() > 0.01 && hin.normalize().dot(blick) > 0.6) treffer(p, t, el, s);
                }
                for (int i = 2; i <= 8; i += 2)
                    Effekte.wolke(p.getLocation().add(blick.clone().setY(0).multiply(i)), el.partikel, i * 6);
            }
            case ANSTURM -> {
                p.setVelocity(blick.clone().multiply(1.8).setY(0.3));
                Set<LivingEntity> schon = new HashSet<>();
                wiederholen(p, 8, 1, i -> {
                    Effekte.wolke(p.getLocation(), el.partikel, 10);
                    for (LivingEntity t : gegner(p, p.getLocation(), 2)) if (schon.add(t)) treffer(p, t, el, s);
                });
            }
            case SPRUNG -> {
                p.setVelocity(blick.clone().multiply(1.1).setY(1.0));
                effekt(p, PotionEffectType.SLOW_FALLING, 2, 0);
                spaeter(p, 25, () -> flaeche(p, el, p.getLocation(), 5, s));
            }
            case AURA -> {
                effekt(p, PotionEffectType.SPEED, 5, 0);
                wiederholen(p, 5, 20, i -> flaeche(p, el, p.getLocation(), 3.5, s / 3));
            }
            default -> amPunkt(p, el, form, form == Form.NOVA ? p.getLocation() : blickZiel(p, 20));
        }
    }

    // Formen, die an einem Ort wirken (Schwerter und Pfeile)
    private void amPunkt(Player p, Element el, Form form, Location ziel) {
        double s = normal();
        switch (form) {
            case NOVA -> flaeche(p, el, ziel, 5, s);
            case METEOR -> {
                Effekte.ring(ziel, el.partikel, 3.5);
                spaeter(p, 16, () -> {
                    ziel.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, ziel, 1);
                    ziel.getWorld().playSound(ziel, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                    flaeche(p, el, ziel, 3.5, s * 1.3);
                });
            }
            case FELD -> wiederholen(p, 5, 20, i -> {
                Effekte.wolke(ziel, el.partikel, 40);
                flaeche(p, el, ziel, 3.5, s / 3);
            });
            case SOG -> {
                Effekte.ring(ziel, el.partikel, 7);
                for (LivingEntity t : gegner(p, ziel, 7)) {
                    treffer(p, t, el, s / 2);
                    Vector zug = ziel.toVector().subtract(t.getLocation().toVector());
                    if (zug.lengthSquared() > 0.5) t.setVelocity(zug.normalize().multiply(1.1).setY(0.35));
                }
            }
            case KETTE -> {
                Set<LivingEntity> schon = new HashSet<>();
                Location von = ziel;
                for (int i = 0; i < 4; i++) {
                    Location start = von;
                    var naechster = gegner(p, start, 8).stream().filter(t -> !schon.contains(t))
                            .min(Comparator.comparingDouble(t -> t.getLocation().distanceSquared(start))).orElse(null);
                    if (naechster == null) break;
                    schon.add(naechster);
                    Vector weg = naechster.getLocation().toVector().subtract(start.toVector());
                    for (double d = 0; d < 1; d += 0.1)
                        start.getWorld().spawnParticle(el.partikel, start.clone().add(weg.clone().multiply(d)).add(0, 1, 0), 2, 0, 0, 0, 0);
                    von = naechster.getLocation();
                    treffer(p, naechster, el, s);
                }
            }
            default -> {}
        }
    }

    void ultimate(Player p, Element el) {
        double s = plugin.getConfig().getDouble("waffen-schaden-op", 14);
        p.showTitle(net.kyori.adventure.title.Title.title(Component.empty(), text(el.titel.toUpperCase() + "-ULTIMATE", el.farbe)));
        for (Player o : p.getWorld().getPlayers())
            if (o.getLocation().distanceSquared(p.getLocation()) < 48 * 48) o.playSound(o, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        Effekte.wolke(p.getLocation(), el.partikel, 200);
        Effekte.ring(p.getLocation(), el.partikel, 10);
        switch (el) {
            case FEUER -> {
                effekt(p, PotionEffectType.FIRE_RESISTANCE, 15, 0);
                Location mitte = p.getLocation();
                // Wellen, die nach außen wandern
                wiederholen(p, 5, 8, i -> {
                    Effekte.ring(mitte, Particle.FLAME, 2 + i * 2);
                    Effekte.ring(mitte, Particle.LAVA, 2 + i * 2);
                    mitte.getWorld().playSound(mitte, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
                    if (i % 2 == 0) flaeche(p, el, mitte, 4 + i * 2, s / 2);
                });
            }
            case EIS -> {
                p.heal(8);
                for (LivingEntity t : gegner(p, p.getLocation(), 10)) {
                    treffer(p, t, el, s);
                    effekt(t, PotionEffectType.SLOWNESS, 4, 6);
                    effekt(t, PotionEffectType.MINING_FATIGUE, 4, 2);
                    t.setFreezeTicks(300);
                }
            }
            case BLITZ -> {
                effekt(p, PotionEffectType.SPEED, 8, 2);
                effekt(p, PotionEffectType.STRENGTH, 8, 0);
                wiederholen(p, 4, 10, i -> {
                    for (LivingEntity t : gegner(p, p.getLocation(), 14)) treffer(p, t, el, s / 3);
                });
            }
            case LUFT -> {
                Location start = p.getLocation();
                List<LivingEntity> ziele = gegner(p, start, 15).stream().limit(6).toList();
                effekt(p, PotionEffectType.RESISTANCE, 4, 2);
                wiederholen(p, ziele.size(), 5, i -> {
                    LivingEntity t = ziele.get(i);
                    if (t.isDead() || !t.getWorld().equals(p.getWorld())) return;
                    Effekte.wolke(t.getLocation(), Particle.SWEEP_ATTACK, 6);
                    p.getWorld().playSound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
                    treffer(p, t, el, s);
                });
                if (ziele.isEmpty()) p.setVelocity(new Vector(0, 1.5, 0));
                effekt(p, PotionEffectType.SLOW_FALLING, 5, 0);
            }
            case SCHATTEN -> {
                effekt(p, PotionEffectType.INVISIBILITY, 6, 0);
                effekt(p, PotionEffectType.STRENGTH, 6, 1);
                effekt(p, PotionEffectType.SPEED, 6, 1);
                for (LivingEntity t : gegner(p, p.getLocation(), 10)) {
                    treffer(p, t, el, s);
                    effekt(t, PotionEffectType.DARKNESS, 8, 0);
                    effekt(t, PotionEffectType.WEAKNESS, 8, 0);
                }
            }
            case NATUR -> {
                p.heal(40);
                effekt(p, PotionEffectType.REGENERATION, 10, 1);
                effekt(p, PotionEffectType.RESISTANCE, 10, 1);
                for (LivingEntity t : gegner(p, p.getLocation(), 12)) {
                    treffer(p, t, el, s * 0.7);
                    t.setVelocity(new Vector());
                    effekt(t, PotionEffectType.SLOWNESS, 5, 6);
                    effekt(t, PotionEffectType.POISON, 8, 1);
                }
            }
        }
    }

    static List<Waffe> alle() { return ALLE; }
}
