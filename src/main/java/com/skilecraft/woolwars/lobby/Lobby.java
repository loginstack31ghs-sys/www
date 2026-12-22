package com.skilecraft.woolwars.lobby;

import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.map.VoidGenerator;
import com.skilecraft.woolwars.npc.NpcManager;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Lobiyi, bekleme odasini ve NPC'yi otomatik kurar (ww_lobby dunyasi). */
public final class Lobby implements Listener {
    private static final String WORLD = "ww_lobby";

    private final JavaPlugin plugin;
    private final ArenaManager arenas;
    private final NpcManager npc;

    public Lobby(JavaPlugin plugin, ArenaManager arenas, NpcManager npc) {
        this.plugin = plugin;
        this.arenas = arenas;
        this.npc = npc;
    }

    /** Yoneticinin daha once ayarladigi konumlarin ustune yazmaz. */
    public void setup() {
        World w = new WorldCreator(WORLD).generator(new VoidGenerator()).createWorld();
        if (w == null) {
            plugin.getLogger().severe("Lobi dunyasi olusturulamadi");
            return;
        }
        // Ana platform (x=0) ve bekleme odasi (x=200)
        if (w.getBlockAt(0, 99, 0).getType().isAir()) room(w, 0, 12, Material.QUARTZ_BLOCK, Material.LIGHT_BLUE_WOOL);
        if (w.getBlockAt(200, 99, 0).getType().isAir()) room(w, 200, 9, Material.SMOOTH_STONE, Material.LIME_WOOL);
        w.setSpawnLocation(0, 100, -6);
        if (!arenas.has("lobby")) arenas.setLocation("lobby", new Location(w, 0.5, 100, -5.5, 0f, 0f));
        if (!arenas.has("waiting-lobby")) arenas.setLocation("waiting-lobby", new Location(w, 200.5, 100, 0.5));
        if (npc.needsSetup()) npc.create(new Location(w, 0.5, 100, 2.5, 180f, 0f));
        w.save();
    }

    private void room(World w, int cx, int radius, Material floor, Material trim) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                boolean edge = Math.abs(x) == radius || Math.abs(z) == radius;
                boolean light = x % 4 == 0 && z % 4 == 0;
                w.getBlockAt(cx + x, 99, z).setType(light ? Material.SEA_LANTERN : edge ? trim : floor, false);
                if (!edge) continue;
                w.getBlockAt(cx + x, 100, z).setType(trim, false);
                for (int y = 101; y <= 103; y++) w.getBlockAt(cx + x, y, z).setType(Material.BARRIER, false);
            }
    }

    private boolean protectedFrom(Player p) {
        return p.getWorld().getName().equals(WORLD)
                && !(p.hasPermission("woolwars.admin") && p.getGameMode() == GameMode.CREATIVE);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!plugin.getConfig().getBoolean("lobby.teleport-on-join", true)) return;
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) p.teleport(arenas.location("lobby"));
        }, 2L);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (protectedFrom(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (protectedFrom(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (npc.isNpc(e.getEntity())
                || e.getEntity() instanceof Player && e.getEntity().getWorld().getName().equals(WORLD))
            e.setCancelled(true);
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity().getWorld().getName().equals(WORLD)) e.setCancelled(true);
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld().getName().equals(WORLD)
                && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }
}
