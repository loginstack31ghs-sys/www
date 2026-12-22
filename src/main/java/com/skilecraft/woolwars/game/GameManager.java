package com.skilecraft.woolwars.game;

import com.skilecraft.woolwars.arena.Arena;
import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.kits.Kits;
import com.skilecraft.woolwars.loot.Loot;
import com.skilecraft.woolwars.player.Snapshots;
import com.skilecraft.woolwars.stats.Stats;
import com.skilecraft.woolwars.utilities.Files2;
import com.skilecraft.woolwars.utilities.Settings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Queue, eslestirme ve oyun ornekleri. */
public final class GameManager {
    final JavaPlugin plugin;
    final Settings settings;
    final ArenaManager arenas;
    final Items items;
    final Kits kits;
    final Loot loot;
    final Snapshots snapshots;
    final Stats stats;
    private final Map<String, Game> games = new LinkedHashMap<>();

    public GameManager(JavaPlugin plugin, Settings settings, ArenaManager arenas, Items items, Kits kits,
                       Loot loot, Snapshots snapshots, Stats stats) {
        this.plugin = plugin;
        this.settings = settings;
        this.arenas = arenas;
        this.items = items;
        this.kits = kits;
        this.loot = loot;
        this.snapshots = snapshots;
        this.stats = stats;
        removeLeftovers();
        Bukkit.getScheduler().runTaskTimer(plugin, () -> games.values().forEach(Game::tick), 20L, 20L);
    }

    /** Cokmeden kalan oyun kopyalarini siler. */
    private void removeLeftovers() {
        File[] folders = Bukkit.getWorldContainer().listFiles((dir, name) -> name.startsWith("ww_game_"));
        if (folders == null) return;
        for (File folder : folders) {
            if (Bukkit.getWorld(folder.getName()) != null) continue;
            try {
                Files2.delete(folder);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Silinemedi: " + folder, e);
            }
        }
    }

    public Game gameOf(Player p) {
        for (Game g : games.values()) if (g.members.containsKey(p.getUniqueId())) return g;
        return null;
    }

    public Game game(String arenaId) {
        return games.get(arenaId);
    }

    public Game.State state(Arena a) {
        if (!a.enabled) return Game.State.DISABLED;
        Game g = games.get(a.id);
        return g == null ? Game.State.WAITING : g.state;
    }

    public int playing() {
        return games.values().stream().mapToInt(g -> g.members.size()).sum();
    }

    /** En dolu uygun arenaya ekler. */
    public void join(Player p) {
        if (gameOf(p) != null) {
            p.sendMessage(settings.msg("already-joined"));
            return;
        }
        List<Game> options = new ArrayList<>();
        for (Arena a : arenas.all()) {
            if (!a.enabled || a.problem() != null) continue;
            Game g = games.computeIfAbsent(a.id, id -> new Game(this, a));
            if ((g.state == Game.State.WAITING || g.state == Game.State.COUNTDOWN) && g.members.size() < a.maxPlayers)
                options.add(g);
        }
        Game best = options.stream().max(Comparator.comparingInt(g -> g.members.size())).orElse(null);
        if (best == null) {
            p.sendMessage(settings.msg("no-arena"));
            return;
        }
        p.leaveVehicle();
        if (!snapshots.save(p)) {
            p.sendMessage(settings.msg("start-failed"));
            return;
        }
        best.add(p);
    }

    public void leave(Player p) {
        Game g = gameOf(p);
        if (g != null) g.remove(p);
    }

    public boolean stop(String arenaId) {
        Game g = games.get(arenaId);
        if (g == null) return false;
        g.stop();
        return true;
    }

    public void forget(String arenaId) {
        stop(arenaId);
        games.remove(arenaId);
    }

    public boolean forceStart(String arenaId) {
        Game g = games.get(arenaId);
        if (g == null || g.members.size() < 2) return false;
        g.forceStart();
        return true;
    }

    public void shutdown() {
        games.values().forEach(Game::stop);
    }

    ItemStack menuItem(Material material, String name) {
        return Items.named(material, name, List.of());
    }

    void reward(String type, String player) {
        for (String command : settings.get("rewards").getStringList(type))
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("%player%", player));
    }
}
