package com.skilecraft.woolwars.arena;

import com.skilecraft.woolwars.map.VoidGenerator;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** arenas.yml: arena ayarlari ve lobi konumlari. Harita dosyalarina yazmaz. */
public final class ArenaManager {
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public ArenaManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = data.getConfigurationSection("arenas");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            Arena a = new Arena(id, s.getString("world"));
            a.enabled = s.getBoolean("enabled");
            a.maxPlayers = s.getInt("max-players", 24);
            a.border = s.getInt("border", 50);
            a.floorStart = s.getInt("floor-start", 50);
            a.floorMax = s.getInt("floor-max", 80);
            a.center = s.getString("center");
            a.spectator = s.getString("spectator");
            a.waitingLobby = s.getString("waiting-lobby");
            a.spawns.addAll(s.getStringList("spawns"));
            a.chests.addAll(s.getStringList("chests"));
            arenas.put(id, a);
        }
    }

    public Arena get(String id) {
        return arenas.get(id);
    }

    public Collection<Arena> all() {
        return arenas.values();
    }

    public Arena create(String id, String world) {
        Arena a = new Arena(id, world);
        arenas.put(id, a);
        save();
        return a;
    }

    public void delete(String id) {
        arenas.remove(id);
        save();
    }

    public void save() {
        data.set("arenas", null);
        for (Arena a : arenas.values()) {
            String p = "arenas." + a.id + ".";
            data.set(p + "world", a.world);
            data.set(p + "enabled", a.enabled);
            data.set(p + "max-players", a.maxPlayers);
            data.set(p + "border", a.border);
            data.set(p + "floor-start", a.floorStart);
            data.set(p + "floor-max", a.floorMax);
            data.set(p + "center", a.center);
            data.set(p + "spectator", a.spectator);
            data.set(p + "waiting-lobby", a.waitingLobby);
            data.set(p + "spawns", a.spawns);
            data.set(p + "chests", a.chests);
        }
        write();
    }

    private void write() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "arenas.yml kaydedilemedi", e);
        }
    }

    public boolean has(String key) {
        return data.contains(key);
    }

    public void setLocation(String key, Location l) {
        data.set(key, l.getWorld().getName() + "," + l.getX() + "," + l.getY() + "," + l.getZ()
                + "," + l.getYaw() + "," + l.getPitch());
        write();
    }

    /** Kayit yoksa ana dunyanin dogus noktasi. */
    public Location location(String key) {
        String text = data.getString(key);
        if (text != null) {
            String[] p = text.split(",");
            World w = loadWorld(p[0]);
            if (w != null) return new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                    Double.parseDouble(p[3]), Float.parseFloat(p[4]), Float.parseFloat(p[5]));
        }
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    /** Var olan dunya klasorunu yukler; klasor yoksa yeni dunya OLUSTURMAZ. */
    public World loadWorld(String name) {
        World w = Bukkit.getWorld(name);
        if (w != null) return w;
        if (!new File(Bukkit.getWorldContainer(), name).isDirectory()) return null;
        return new WorldCreator(name).generator(new VoidGenerator()).createWorld();
    }

    /** Sablon dunyayi kaydedip kapatir; icindekiler ana lobiye gonderilir. */
    public boolean unload(String name) {
        World w = Bukkit.getWorld(name);
        if (w == null) return true;
        if (w.equals(Bukkit.getWorlds().get(0))) return false;
        Location lobby = location("lobby");
        for (Player p : new java.util.ArrayList<>(w.getPlayers()))
            p.teleport(lobby.getWorld().equals(w) ? Bukkit.getWorlds().get(0).getSpawnLocation() : lobby);
        return Bukkit.unloadWorld(w, true);
    }
}
