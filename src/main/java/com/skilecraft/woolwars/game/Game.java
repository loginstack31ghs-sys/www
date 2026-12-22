package com.skilecraft.woolwars.game;

import com.skilecraft.woolwars.arena.Arena;
import com.skilecraft.woolwars.player.Snapshots;
import com.skilecraft.woolwars.scoreboard.Boards;
import com.skilecraft.woolwars.utilities.Files2;
import com.skilecraft.woolwars.utilities.Text;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

/**
 * Tek bir arenanin mac ornegi. Mac, sablon dunyanin kopyasinda oynanir;
 * sonunda kopya kaydedilmeden silinir, sablon hic degismez.
 */
public final class Game {
    public enum State { WAITING, COUNTDOWN, STARTING, IN_GAME, ENDING, RESETTING, DISABLED }

    public static final class Member {
        public final Player player;
        public String kit;
        public boolean alive = true;
        public int kills;
        String reward;
        public UUID lastAttacker;
        public long lastAttack;
        public final Map<String, Long> cooldowns = new HashMap<>();

        Member(Player player, String kit) {
            this.player = player;
            this.kit = kit;
        }
    }

    private final GameManager manager;
    public final Arena arena;
    public final Map<UUID, Member> members = new LinkedHashMap<>();
    public State state = State.WAITING;
    private World world;
    private int countdown;
    private int elapsed;
    private int floor;
    private int nextRise;
    private int endTimer;
    private BossBar bar;
    private BukkitTask floorTask;

    Game(GameManager manager, Arena arena) {
        this.manager = manager;
        this.arena = arena;
    }

    public String worldName() {
        return "ww_game_" + arena.id;
    }

    public List<Player> alivePlayers() {
        List<Player> list = new ArrayList<>();
        for (Member m : members.values()) if (m.alive) list.add(m.player);
        return list;
    }

    private FileConfiguration config() {
        return manager.plugin.getConfig();
    }

    public boolean running() {
        return state == State.IN_GAME || state == State.ENDING;
    }

    public boolean pvp() {
        return state == State.IN_GAME && elapsed >= config().getInt("game.grace-seconds", 10);
    }

    public boolean inside(Location l) {
        if (world == null || !world.equals(l.getWorld())) return false;
        Location c = Arena.parse(world, arena.center);
        return Math.abs(l.getX() - c.getX()) <= arena.border + 1 && Math.abs(l.getZ() - c.getZ()) <= arena.border + 1
                && l.getBlockY() > floor;
    }

    void broadcast(String message) {
        for (Member m : members.values()) m.player.sendMessage(message);
    }

    private void sound(String key) {
        for (Member m : members.values()) m.player.playSound(m.player.getLocation(), key, 1f, 1f);
    }

    private static void actionBar(Player p, String text) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(Text.color(text)));
    }

    void add(Player player) {
        members.put(player.getUniqueId(), new Member(player, config().getString("game.default-kit", "warrior")));
        Snapshots.clear(player);
        player.setGameMode(GameMode.ADVENTURE);
        String lobbyKey = arena.waitingLobby != null ? "waiting-" + arena.id : "waiting-lobby";
        player.teleport(manager.arenas.location(lobbyKey));
        player.getInventory().setItem(0, manager.menuItem(Material.COMPASS, "&aKit Sec"));
        player.getInventory().setItem(8, manager.menuItem(Material.BARRIER, "&cAyril"));
        broadcast(manager.settings.msg("join", "%player%", player.getName(),
                "%players%", members.size(), "%max%", arena.maxPlayers));
    }

    void remove(Player player) {
        Member m = members.get(player.getUniqueId());
        if (m == null) return;
        if (state == State.IN_GAME && m.alive) eliminate(player, "leave");
        members.remove(player.getUniqueId());
        release(m);
    }

    private void release(Player player) {
        if (bar != null) bar.removePlayer(player);
        Boards.clear(player);
        manager.snapshots.restore(player, manager.arenas.location("lobby"));
    }

    /** Odul, envanter geri yuklendikten sonra verilir ki silinmesin. */
    private void release(Member m) {
        release(m.player);
        if (m.reward != null && manager.plugin.isEnabled()) manager.reward(m.reward, m.player.getName());
        m.reward = null;
    }

    void tick() {
        switch (state) {
            case WAITING, COUNTDOWN -> lobbyTick();
            case IN_GAME -> gameTick();
            case ENDING -> {
                if (--endTimer <= 0) reset();
            }
            default -> {
            }
        }
        updateBoards();
    }

    private void lobbyTick() {
        int min = Math.max(2, config().getInt("game.min-players", 2));
        if (members.size() < min) {
            if (state == State.COUNTDOWN) broadcast(manager.settings.msg("countdown-cancelled"));
            state = State.WAITING;
            return;
        }
        if (state == State.WAITING) {
            state = State.COUNTDOWN;
            countdown = config().getInt("game.countdown", 30);
        }
        if (members.size() >= arena.maxPlayers) countdown = Math.min(countdown, config().getInt("game.full-countdown", 10));
        if (countdown <= 0) {
            prepare();
            return;
        }
        if (countdown <= 5 || countdown % 10 == 0) {
            broadcast(manager.settings.msg("countdown", "%time%", countdown));
            sound("minecraft:block.note_block.pling");
        }
        countdown--;
    }

    void forceStart() {
        if (state == State.WAITING || state == State.COUNTDOWN) prepare();
    }

    /** Sablonu kapatir, arka planda kopyalar, ana thread'de yukler. */
    private void prepare() {
        if (members.size() < 2) return;
        state = State.STARTING;
        File source = new File(Bukkit.getWorldContainer(), arena.world);
        File target = new File(Bukkit.getWorldContainer(), worldName());
        if (!source.isDirectory() || Bukkit.getWorld(worldName()) != null || !manager.arenas.unload(arena.world)) {
            abort("Sablon dunya hazirlanamadi: " + arena.world, null);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(manager.plugin, () -> {
            IOException error = null;
            try {
                Files2.delete(target);
                Files2.copyWorld(source, target);
            } catch (IOException e) {
                error = e;
            }
            IOException failure = error;
            if (!manager.plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(manager.plugin, () -> {
                if (state != State.STARTING) return;
                if (failure != null) abort("Dunya kopyalanamadi", failure);
                else begin();
            });
        });
    }

    private void abort(String reason, Exception e) {
        manager.plugin.getLogger().log(Level.SEVERE, reason, e);
        broadcast(manager.settings.msg("start-failed"));
        stop();
    }

    private void begin() {
        if (members.size() < 2) {
            state = State.WAITING;
            return;
        }
        world = manager.arenas.loadWorld(worldName());
        if (world == null) {
            abort("Oyun dunyasi yuklenemedi", null);
            return;
        }
        world.setAutoSave(false);
        for (String pos : arena.chests) {
            Block block = Arena.parse(world, pos).getBlock();
            if (block.getState() instanceof Container c) manager.loot.fill(c.getInventory());
        }
        state = State.IN_GAME;
        elapsed = 0;
        floor = arena.floorStart;
        nextRise = config().getInt("floor.first-delay", 90);
        bar = Bukkit.createBossBar("", BarColor.RED, BarStyle.SOLID);
        List<String> spawns = new ArrayList<>(arena.spawns);
        java.util.Collections.shuffle(spawns);
        int i = 0;
        for (Member m : members.values()) {
            Player p = m.player;
            Snapshots.clear(p);
            p.setGameMode(GameMode.SURVIVAL);
            p.teleport(Arena.parse(world, spawns.get(i++ % spawns.size())));
            manager.kits.give(p, m.kit);
            p.getInventory().setItem(8, manager.menuItem(Material.NETHER_STAR, "&bOzel Uretim"));
            p.sendTitle(Text.color("&b&lWOOL WARS"), Text.color("&7Son kisi sen ol!"), 5, 40, 10);
            bar.addPlayer(p);
        }
        sound("minecraft:entity.ender_dragon.growl");
    }

    private void gameTick() {
        elapsed++;
        nextRise--;
        int interval = Math.max(5, config().getInt("floor.interval", 30));
        if (nextRise <= 0 && floor < arena.floorMax && floorTask == null) {
            rise(Math.max(1, config().getInt("floor.amount", 1)));
            nextRise = interval;
        }
        for (Member m : new ArrayList<>(members.values())) {
            if (state != State.IN_GAME) return;
            if (!m.player.getWorld().equals(world)) continue;
            Location l = m.player.getLocation();
            if (m.alive && (l.getBlockY() <= floor || !inside(l))) eliminate(m.player, "floor");
            else if (m.alive) actionBar(m.player, floor >= arena.floorMax ? "&cZemin son seviyede!"
                    : "&eYukselmeye &f" + Math.max(0, nextRise) + " sn &7| Zemin: &c" + floor);
        }
        if (bar != null) {
            bar.setTitle(Text.color("&cYukselen zemin: " + floor + " / " + arena.floorMax));
            bar.setProgress(Math.max(0, Math.min(1, (double) nextRise / Math.max(interval, config().getInt("floor.first-delay", 90)))));
        }
        if (nextRise == 5 && floor < arena.floorMax) {
            broadcast(manager.settings.msg("floor-warning"));
            sound("minecraft:block.note_block.bass");
        }
        checkWinner();
    }

    /** Yeni katmanlari tick basina sinirli sayida blokla doldurur. */
    private void rise(int amount) {
        int from = floor + 1;
        int to = Math.min(arena.floorMax, floor + amount);
        floor = to;
        Material material = Material.matchMaterial(config().getString("floor.material", "MAGMA_BLOCK"));
        Material fill = material == null || !material.isBlock() ? Material.MAGMA_BLOCK : material;
        Location c = Arena.parse(world, arena.center);
        int r = arena.border;
        int side = r * 2 + 1;
        int total = side * side * (to - from + 1);
        int perTick = Math.max(200, config().getInt("floor.blocks-per-tick", 2000));
        int[] index = {0};
        floorTask = Bukkit.getScheduler().runTaskTimer(manager.plugin, () -> {
            for (int n = 0; n < perTick && index[0] < total; n++, index[0]++) {
                int i = index[0];
                Block b = world.getBlockAt(c.getBlockX() - r + i % side, from + i / (side * side),
                        c.getBlockZ() - r + i / side % side);
                if (b.getType().isAir()) b.setType(fill, false);
            }
            if (index[0] >= total) stopFloor();
        }, 1L, 1L);
        for (Player p : alivePlayers()) {
            p.spawnParticle(Particle.LAVA, p.getLocation(), 20, 3, 0, 3);
            p.playSound(p.getLocation(), "minecraft:block.lava.pop", 1f, 0.8f);
        }
    }

    private void stopFloor() {
        if (floorTask != null) floorTask.cancel();
        floorTask = null;
    }

    public void attacked(Player victim, Player attacker) {
        Member m = members.get(victim.getUniqueId());
        if (m == null) return;
        m.lastAttacker = attacker.getUniqueId();
        m.lastAttack = System.currentTimeMillis();
    }

    public void eliminate(Player player, String cause) {
        Member m = members.get(player.getUniqueId());
        if (m == null || !m.alive || state != State.IN_GAME) return;
        m.alive = false;
        Member killer = m.lastAttacker != null && System.currentTimeMillis() - m.lastAttack < 10000
                ? members.get(m.lastAttacker) : null;
        if (killer != null) killer.kills++;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && manager.items.idOf(stack) == null && stack.getType() != Material.NETHER_STAR)
                player.getWorld().dropItemNaturally(player.getLocation(), stack);
        }
        Snapshots.clear(player);
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(Arena.parse(world, arena.spectator != null ? arena.spectator : arena.center));
        broadcast(manager.settings.msg(killer == null ? "eliminated" : "killed",
                "%player%", player.getName(), "%killer%", killer == null ? "" : killer.player.getName()));
        manager.stats.record(player.getUniqueId(), player.getName(), false, m.kills, !cause.equals("leave"), elapsed);
        m.reward = "participant";
        checkWinner();
    }

    private void checkWinner() {
        if (state != State.IN_GAME) return;
        List<Player> alive = alivePlayers();
        if (alive.size() > 1) return;
        state = State.ENDING;
        endTimer = config().getInt("game.end-seconds", 8);
        stopFloor();
        if (alive.isEmpty()) {
            broadcast(manager.settings.msg("draw"));
            return;
        }
        Player winner = alive.get(0);
        Member m = members.get(winner.getUniqueId());
        broadcast(manager.settings.msg("winner", "%player%", winner.getName()));
        for (Member other : members.values())
            other.player.sendTitle(Text.color("&6&l" + winner.getName()), Text.color("&eKazandi!"), 5, 60, 10);
        sound("minecraft:ui.toast.challenge_complete");
        manager.stats.record(winner.getUniqueId(), winner.getName(), true, m.kills, false, elapsed);
        m.reward = "winner";
    }

    /** Herkesi cikarir ve kopya dunyayi siler. */
    void stop() {
        state = State.RESETTING;
        stopFloor();
        for (Member m : new ArrayList<>(members.values())) release(m);
        members.clear();
        if (bar != null) bar.removeAll();
        bar = null;
        cleanup();
    }

    private void reset() {
        stop();
    }

    private void cleanup() {
        World w = Bukkit.getWorld(worldName());
        if (w != null) {
            Location fallback = Bukkit.getWorlds().get(0).getSpawnLocation();
            for (Player p : new ArrayList<>(w.getPlayers())) p.teleport(fallback);
            if (!Bukkit.unloadWorld(w, false)) {
                manager.plugin.getLogger().severe("Oyun dunyasi kapatilamadi: " + worldName());
                state = State.DISABLED;
                return;
            }
        }
        world = null;
        try {
            Files2.delete(new File(Bukkit.getWorldContainer(), worldName()));
            state = State.WAITING;
        } catch (IOException e) {
            manager.plugin.getLogger().log(Level.SEVERE, "Oyun dunyasi silinemedi: " + worldName(), e);
            state = State.DISABLED;
        }
    }

    private void updateBoards() {
        var y = manager.settings.get("scoreboard");
        for (Member m : members.values()) {
            String section = state == State.WAITING || state == State.COUNTDOWN || state == State.STARTING
                    ? "waiting" : m.alive ? "game" : "spectator";
            Boards.show(m.player, y.getString("title", "&b&lWOOL WARS"), y.getStringList(section),
                    "%players%", members.size(), "%maxplayers%", arena.maxPlayers,
                    "%countdown%", state == State.COUNTDOWN ? countdown : "-", "%kit%", m.kit,
                    "%arena%", arena.id, "%alive%", alivePlayers().size(), "%kills%", m.kills,
                    "%floorlevel%", floor, "%time%", Math.max(0, nextRise),
                    "%spectators%", members.size() - alivePlayers().size());
        }
    }
}
