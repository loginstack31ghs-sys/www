package com.skilecraft.woolwars.map;

import com.skilecraft.woolwars.arena.Arena;
import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.map.generator.Blueprint;
import com.skilecraft.woolwars.map.generator.Maps;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** Test dunyalarinin uretimi ve maps.yml kaydi. Yalnizca ana thread'den cagrilir. */
public final class MapManager {
    public enum Status { QUEUED, GENERATING, READY, DELETED }

    private static final String PREFIX = "ww_";

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final ArrayDeque<String> queue = new ArrayDeque<>();
    private BukkitTask task;
    private String current;

    private final ArenaManager arenas;

    public MapManager(JavaPlugin plugin, ArenaManager arenas) {
        this.arenas = arenas;
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "maps.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    /** Ilk kurulumda uretir; yarim kalani bastan uretir; hazir olani yalnizca yukler. */
    public void start() {
        for (String id : Maps.IDS) {
            Status status = status(id);
            if (status == Status.DELETED) continue;
            if (status == Status.READY && folder(id).isDirectory()) {
                if (arenas.get(id) == null) register(id, Maps.create(id));
            } else enqueue(id);
        }
    }

    public void shutdown() {
        // Durum GENERATING olarak kalir; sonraki acilista yeniden uretilir
        if (task != null) task.cancel();
        task = null;
        queue.clear();
    }

    public Status status(String id) {
        String value = data.getString("maps." + id + ".status");
        return value == null ? null : Status.valueOf(value);
    }

    public boolean isBusy(String id) {
        return id.equals(current) || queue.contains(id);
    }

    /** Harita yoksa kuyruga ekler. */
    public boolean generate(String id) {
        if (isBusy(id) || status(id) == Status.READY) return false;
        enqueue(id);
        return true;
    }

    public boolean regenerate(String id) {
        if (isBusy(id) || !removeWorld(id)) return false;
        enqueue(id);
        return true;
    }

    public boolean delete(String id) {
        if (id.equals(current)) return false;
        queue.remove(id);
        if (!removeWorld(id)) return false;
        data.set("maps." + id, null);
        data.set("maps." + id + ".status", Status.DELETED.name());
        arenas.delete(id);
        save();
        return true;
    }

    private File folder(String id) {
        return new File(Bukkit.getWorldContainer(), PREFIX + id);
    }

    private World load(String id) {
        return new WorldCreator(PREFIX + id).generator(new VoidGenerator()).createWorld();
    }

    private void enqueue(String id) {
        // Uretim bitene kadar arenaya girilemez
        Arena a = arenas.get(id);
        if (a != null) {
            a.enabled = false;
            arenas.save();
        }
        setStatus(id, Status.QUEUED);
        queue.add(id);
        if (task == null) next();
    }

    private void next() {
        current = queue.poll();
        if (current == null) return;
        String id = current;
        try {
            Blueprint blueprint = Maps.create(id);
            World world = load(id);
            if (world == null) throw new IllegalStateException("Dunya olusturulamadi");
            setStatus(id, Status.GENERATING);
            build(id, world, blueprint);
        } catch (RuntimeException e) {
            fail(id, e);
        }
    }

    private void build(String id, World world, Blueprint blueprint) {
        Iterator<Map.Entry<Blueprint.Pos, String>> blocks = blueprint.blocks.entrySet().iterator();
        int perTick = Math.max(100, plugin.getConfig().getInt("generation.blocks-per-tick", 2000));
        long budget = Math.max(1, plugin.getConfig().getInt("generation.max-millis-per-tick", 10)) * 1_000_000L;
        plugin.getLogger().info(id + " uretiliyor: " + blueprint.blocks.size() + " blok");
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            try {
                long end = System.nanoTime() + budget;
                for (int i = 0; i < perTick && blocks.hasNext() && System.nanoTime() < end; i++) {
                    Map.Entry<Blueprint.Pos, String> entry = blocks.next();
                    Blueprint.Pos p = entry.getKey();
                    world.getBlockAt(p.x(), p.y(), p.z()).setType(Material.valueOf(entry.getValue()), false);
                }
                if (!blocks.hasNext()) finish(id, world, blueprint);
            } catch (RuntimeException e) {
                task.cancel();
                fail(id, e);
            }
        }, 1L, 1L);
    }

    private void finish(String id, World world, Blueprint blueprint) {
        task.cancel();
        task = null;
        world.setSpawnLocation(blueprint.center.x(), blueprint.center.y(), blueprint.center.z());
        world.save();
        register(id, blueprint);
        arenas.unload(PREFIX + id);
        setStatus(id, Status.READY);
        plugin.getLogger().info(id + " hazir.");
        next();
    }

    private void fail(String id, RuntimeException e) {
        plugin.getLogger().log(Level.SEVERE, id + " uretilemedi", e);
        task = null;
        next();
    }

    private void register(String id, Blueprint b) {
        Arena a = arenas.create(id, PREFIX + id);
        for (Blueprint.Pos p : b.spawns) a.spawns.add(p.x() + "," + p.y() + "," + p.z());
        for (Blueprint.Pos p : b.chests) a.chests.add(p.x() + "," + p.y() + "," + p.z());
        a.center = b.center.x() + "," + b.center.y() + "," + b.center.z();
        a.spectator = "0," + (b.center.y() + 20) + ",0";
        a.border = b.half;
        a.floorStart = b.floorStart;
        a.floorMax = b.floorStart + 22;
        a.enabled = true;
        arenas.save();
    }

    /** Yalnizca eklentinin kendi ww_ test dunyalarini siler. */
    private boolean removeWorld(String id) {
        if (!Maps.IDS.contains(id)) return false;
        World world = Bukkit.getWorld(PREFIX + id);
        if (world != null) {
            Location lobby = Bukkit.getWorlds().get(0).getSpawnLocation();
            for (Player player : new ArrayList<>(world.getPlayers())) player.teleport(lobby);
            if (!Bukkit.unloadWorld(world, false)) return false;
        }
        Path root = folder(id).toPath();
        if (!Files.exists(root)) return true;
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
                    Files.delete(path);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException error) throws IOException {
                    if (error != null) throw error;
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
            return true;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Dunya silinemedi: " + root, e);
            return false;
        }
    }

    private void setStatus(String id, Status status) {
        data.set("maps." + id + ".status", status.name());
        save();
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "maps.yml kaydedilemedi", e);
        }
    }
}
