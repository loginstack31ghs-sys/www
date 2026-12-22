package com.skilecraft.woolwars;

import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.commands.WoolWarsCommand;
import com.skilecraft.woolwars.crafting.Menus;
import com.skilecraft.woolwars.game.GameManager;
import com.skilecraft.woolwars.items.Items;
import com.skilecraft.woolwars.kits.Kits;
import com.skilecraft.woolwars.listeners.GameListener;
import com.skilecraft.woolwars.lobby.Lobby;
import com.skilecraft.woolwars.loot.Loot;
import com.skilecraft.woolwars.map.MapManager;
import com.skilecraft.woolwars.npc.NpcManager;
import com.skilecraft.woolwars.player.Snapshots;
import com.skilecraft.woolwars.stats.Stats;
import com.skilecraft.woolwars.utilities.Settings;
import org.bukkit.plugin.java.JavaPlugin;

public final class WoolWars extends JavaPlugin {
    private MapManager maps;
    private GameManager games;
    private Stats stats;
    private NpcManager npc;

    @Override
    public void onEnable() {
        Settings settings = new Settings(this);
        ArenaManager arenas = new ArenaManager(this);
        Items items = new Items(this, settings);
        Kits kits = new Kits(settings, items);
        Menus menus = new Menus(settings, items, kits);
        Snapshots snapshots = new Snapshots(this);
        stats = new Stats(this);
        maps = new MapManager(this, arenas);
        games = new GameManager(this, settings, arenas, items, kits, new Loot(settings, items), snapshots, stats);
        npc = new NpcManager(this, settings, games);
        getServer().getPluginManager().registerEvents(
                new GameListener(games, items, menus, settings, snapshots, arenas, npc), this);
        Lobby lobby = new Lobby(this, arenas, npc);
        getServer().getPluginManager().registerEvents(lobby, this);
        WoolWarsCommand command = new WoolWarsCommand(this, settings, maps, arenas, games, menus, stats, npc);
        getCommand("ww").setExecutor(command);
        getCommand("ww").setTabCompleter(command);
        // Dunyalar sunucu tamamen acildiktan sonra islenir
        getServer().getScheduler().runTask(this, () -> {
            lobby.setup();
            maps.start();
        });
    }

    @Override
    public void onDisable() {
        if (maps != null) maps.shutdown();
        if (games != null) games.shutdown();
        if (npc != null) npc.despawn();
        if (stats != null) stats.close();
    }
}
