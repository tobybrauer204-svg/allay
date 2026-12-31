package de.teamler;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Die Namen muessen exakt zum Resource Pack passen, sonst fehlt die Textur. */
final class Items {
    static NamespacedKey KEY;
    static final String SPECIAL = "Thousand Demon Daggers";
    static final String HOLE = "Schwarzes Loch";

    static final List<String> SWORDS = List.of("Nature Sword","Demonic Sword","Piercer","Runic Piercer","Spider Sword",
        "Dragon Sword","Azure Sabre","Azure Dagger","Azure Greatsword","Oculus","Void Oculus","Moonlight","Iron Broadsword",
        "Demonslayer's Greatsword","Demon's Blood Blade","Ancient Greatslab","Solstice","Calamity Blade","Vesper",
        "Iron Dagger","Flamberge","Gloomsteel Knife","Gloomsteel Katana","Lycanbane","Claymore","Grand Claymore",
        "Vindicator","Crystal Frostblade","Ethereal Frostblade","Iron Sai","Vengeance Blade","Uchigatana",
        "Wooden Tonfa","Amethyst Greatblade","Black Iron Greatsword","Valhakyra","Phantomguard Greatsword",
        "Nocturne","Ravenous Blade","Talonbrand","Vaelith","Winterthorn","Zenith");
    static final List<String> MAJESTICA = List.of("Abominable Blade","Abominable Greatsaber","Abominable Scythe","Acidic Cleaver","Amethyst Shuriken","Ancient Royal Great Sword","Aquantic Sacred Blade","Ocean Rage","Arcanethyst","Ashura Blade","Awakened Lichblade","Bloody Death","Bramblethorn","Brimstone Claymore","Carian Knight's Sword","Chrono Blade","Corrupted Mythic Blade","Creation Splitter","Crescent Rose","Cyber Katana","Cyber Mantis Blade","Cybernetic Katana","Cybernetic Knife","Cybernetic Sawblade","Cyber Blade","Dainsleif","Dark Blade","Dark Cleaver","Death Knight Dagger","Death Knight Sword","Demigod's Unholy Blade","Demigod's Unholy Halberd","Demonic Blade","Demonic Cleaver","Demon Lords Great Axe","Demon Lords Sword","Divine Justice","Divine Reaper","Divine Axe Rhitta","Divine Punisher","Dragon Slaying Blade","Edge Of The Astral Plane","Emberblade","Enigma","Epic Sword","Estoc","Fallen God's Spear","Fallen God's Sword","Floral Longsword","Floral Sabre","Forest Guardian Glaive","Frost Axe","Frost Blade","Frost Scythe","Wraith Scythe","Hearthflame","Hero Sword","Hornets Needle","Icewhisper","Jade Halberd","Katana","Legendary Sword","Longsword","Magiscythe","Masamune","Mjolnir","Molten Blade","Molten Sword","Moonlight Greatsword","Muramasa","Mystical Spellblade","Mythic Blade","Partisan","Pharaoh's Treasure","Phoenix's Grace","Power Fuse Hammer","Power Fuse Sword","Ribbon Cleaver","Righteous Relic","Rivers Of Blood","Royal Chakram","Royal Rapier","Sabre","Sacred Tree Blade","Scissor Blade","Sculk Cleaver","Sculk Scythe","Sculk Sword","Sentinel's Will","Silverine Blade","Soul Collector","Soul Devourer","Soul Claws","Soul Edge","Soul Harvester","Soulrender","Soulstealer","Stars Edge","Steel Sword","Stop Sign","Stormbringer","Storms Edge","Sunbreak","Tengens Blade","Terra Blade","Thunderbrand","Thunder Bringer","Blade Of The Plague","Vampiric Needle","Wakizashi","Watcher Claymore","Watching Warglaive","Waxweaver","Whisperwind","Wickpiercer","Yoru");
    static final List<String> AXES = List.of("Treacherous Axe","Treacherous Cleaver","Skeleton Axe","Crimson Cleaver",
        "Azure Greataxe","Iron Battle Axe","Sacrificial Cleaver","Emerald Greatcleaver","Gloomsteel Greataxe",
        "Revenant's Gravecleaver","Iron Greataxe","Crescent Greataxe","Berserker's Greataxe","Berserker's Cleaver",
        "Viridian Greataxe","Black Iron Greataxe","Gilded Phoenix Greataxe");
    static final List<String> PICKS = List.of("Talonpick","Viridian Pickaxe","Amethyst Greatpick","Demon's Blood Pick","Azure Pickaxe");
    static final List<String> SHOVELS = List.of("Viridian Shovel","Azure Shovel","Amethyst Greatshovel","Demon's Blood Shovel","Talonshovel");
    static final List<String> SCYTHES = List.of("Azure Scythe","Crystal Frostscythe","Iron Hay Scythe","Iron Hay Sickle",
        "Iron Scythe","Windreaper","Revenant's Gravescepter","Revenant's Darkscepter");
    static final List<String> SPEARS = List.of("Iron Polearm","Iron Halberd","Phantomguard Partisan","Heavenly Partisan");
    static final List<String> MACES = List.of("Iron Mace","Treacherous Bludgeon","Wooden Bludgeon","Black Iron Clobberer");

    static void init(Teamler plugin) { KEY = new NamespacedKey(plugin, "item"); }

    static ItemStack make(Material m, String name) {
        ItemStack i = new ItemStack(m);
        ItemMeta meta = i.getItemMeta();
        meta.displayName(Component.text(name)); // kein Stil, sonst greift die Textur nicht
        meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, name);
        meta.setUnbreakable(true);
        i.setItemMeta(meta);
        return i;
    }

    static ItemStack weapon(String n) {
        Material m = Material.NETHERITE_SWORD;
        if (AXES.contains(n)) m = Material.NETHERITE_AXE;
        else if (PICKS.contains(n)) m = Material.NETHERITE_PICKAXE;
        else if (SHOVELS.contains(n)) m = Material.NETHERITE_SHOVEL;
        else if (SCYTHES.contains(n)) m = Material.NETHERITE_HOE;
        else if (n.equals("Heavenly Partisan")) m = Material.NETHERITE_SWORD; // im Pack keine Speer-Zuordnung
        else if (SPEARS.contains(n)) m = Material.NETHERITE_SPEAR;
        else if (MACES.contains(n)) m = Material.MACE;
        else if (n.equals("Bogen")) m = Material.BOW;
        if (MAJESTICA.contains(n)) m = n.toLowerCase().contains(" axe") ? Material.NETHERITE_AXE : Material.NETHERITE_SWORD;
        return make(m, n);
    }

    static String id(ItemStack i) {
        if (i == null || !i.hasItemMeta()) return null;
        return i.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
    }
}
