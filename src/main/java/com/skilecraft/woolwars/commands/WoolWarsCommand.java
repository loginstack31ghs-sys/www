package com.skilecraft.woolwars.commands;

import com.skilecraft.woolwars.arena.Arena;
import com.skilecraft.woolwars.arena.ArenaManager;
import com.skilecraft.woolwars.crafting.Menus;
import com.skilecraft.woolwars.game.Game;
import com.skilecraft.woolwars.game.GameManager;
import com.skilecraft.woolwars.map.MapManager;
import com.skilecraft.woolwars.map.Schematics;
import com.skilecraft.woolwars.map.VoidGenerator;
import com.skilecraft.woolwars.map.generator.Maps;
import com.skilecraft.woolwars.npc.NpcManager;
import com.skilecraft.woolwars.stats.Stats;
import com.skilecraft.woolwars.utilities.Settings;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class WoolWarsCommand implements TabExecutor {
    private static final List<String> ROOT = List.of("join", "leave", "lobby", "kit", "craft", "stats", "top");
    private static final List<String> ADMIN_ROOT =
            List.of("setlobby", "setwaitinglobby", "reload", "npc", "map", "arena");
    private static final List<String> ACTIONS = List.of("list", "info", "create", "import", "schem", "delete",
            "generate", "regenerate", "enable", "disable", "tp", "setlobby", "setspawn", "removespawn", "setcenter",
            "setborder", "setfloor", "setfloorheight", "setspectator", "addchest", "removechest", "setmaxplayers",
            "forcestart", "stop");

    private final JavaPlugin plugin;
    private final Settings settings;
    private final MapManager maps;
    private final ArenaManager arenas;
    private final GameManager games;
    private final Menus menus;
    private final Stats stats;
    private final NpcManager npc;

    public WoolWarsCommand(JavaPlugin plugin, Settings settings, MapManager maps, ArenaManager arenas,
                           GameManager games, Menus menus, Stats stats, NpcManager npc) {
        this.plugin = plugin;
        this.settings = settings;
        this.maps = maps;
        this.arenas = arenas;
        this.games = games;
        this.menus = menus;
        this.stats = stats;
        this.npc = npc;
    }

    private static boolean say(CommandSender to, String message) {
        to.sendMessage("§e" + message);
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) return say(sender, "/ww " + String.join("|", ROOT));
        String sub = args[0].toLowerCase(Locale.ROOT);
        Player player = sender instanceof Player p ? p : null;
        switch (sub) {
            case "stats" -> {
                String name = args.length > 1 ? args[1] : sender.getName();
                stats.show(name, lines -> lines.forEach(sender::sendMessage));
                return true;
            }
            case "top" -> {
                stats.top(lines -> lines.forEach(sender::sendMessage));
                return true;
            }
            case "lobby" -> {
                if (player == null) return say(sender, "Oyun icinde kullan.");
                games.leave(player);
                player.teleport(arenas.location("lobby"));
                return true;
            }
            case "join", "leave", "kit", "craft" -> {
                if (player == null) return say(sender, "Oyun icinde kullan.");
                Game g = games.gameOf(player);
                if (sub.equals("join")) games.join(player);
                else if (sub.equals("leave")) games.leave(player);
                else if (g == null) return say(sender, "Bir oyunda degilsin.");
                else if (sub.equals("kit")) menus.openKits(player);
                else menus.openCrafting(player);
                return true;
            }
            default -> {
            }
        }
        if (!sender.hasPermission("woolwars.admin")) return say(sender, "Bu komut icin yetkin yok.");
        switch (sub) {
            case "reload" -> {
                settings.reload();
                npc.despawn();
                return say(sender, "Ayarlar yenilendi (veritabani ayari icin sunucuyu yeniden baslat).");
            }
            case "setlobby", "setwaitinglobby" -> {
                if (player == null) return say(sender, "Oyun icinde kullan.");
                arenas.setLocation(sub.equals("setlobby") ? "lobby" : "waiting-lobby", player.getLocation());
                return say(sender, "Kaydedildi.");
            }
            case "npc" -> {
                return npcCommand(sender, player, args);
            }
            case "map", "arena" -> {
                return arenaCommand(sender, player, args);
            }
            default -> {
                return say(sender, "Bilinmeyen komut.");
            }
        }
    }

    private boolean npcCommand(CommandSender sender, Player player, String[] args) {
        String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "info";
        if (action.equals("info")) return say(sender, npc.info());
        if (action.equals("sethologram")) {
            if (args.length < 3) return say(sender, "/ww npc sethologram satir1|satir2|...");
            npc.setHologram(String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
            return say(sender, "Hologram guncellendi.");
        }
        switch (action) {
            case "create" -> {
                if (player == null) return say(sender, "Oyun icinde kullan.");
                npc.create(player.getLocation());
            }
            case "remove" -> npc.remove();
            case "setname" -> {
                if (args.length < 3) return say(sender, "/ww npc setname <ad>");
                npc.setName(String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
            }
            case "tp" -> {
                if (player == null || npc.location() == null) return say(sender, "NPC yok veya oyun disindasin.");
                player.teleport(npc.location());
            }
            default -> {
                return say(sender, "/ww npc create|remove|setname|sethologram|info|tp");
            }
        }
        return say(sender, "Tamam.");
    }

    private boolean arenaCommand(CommandSender sender, Player player, String[] args) {
        if (args.length < 2) return say(sender, "/ww " + args[0] + " <" + String.join("|", ACTIONS) + ">");
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            if (arenas.all().isEmpty()) return say(sender, "Arena yok.");
            arenas.all().forEach(a -> say(sender, a.id + " - " + games.state(a)));
            return true;
        }
        if (args.length < 3) return say(sender, "Isim gerekli.");
        String id = args[2].toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_]{1,32}")) return say(sender, "Isim: kucuk harf, rakam ve _ kullan.");
        String extra = args.length > 3 ? args[3] : null;
        if (action.equals("generate") || action.equals("regenerate")) {
            if (action.equals("generate") && id.equals("all"))
                return say(sender, Maps.IDS.stream().filter(maps::generate).count() + " harita kuyruga eklendi.");
            if (!Maps.IDS.contains(id)) return say(sender, "Test haritalari: " + String.join(", ", Maps.IDS));
            games.forget(id);
            boolean ok = action.equals("generate") ? maps.generate(id) : maps.regenerate(id);
            return say(sender, ok ? "Uretim kuyruga eklendi." : "Yapilamadi.");
        }
        Arena a = arenas.get(id);
        if (action.equals("import") || action.equals("create")) {
            if (a != null) return say(sender, "Bu isimde arena var.");
            String world = extra != null ? extra : player == null ? null : player.getWorld().getName();
            if (world == null || !new File(Bukkit.getWorldContainer(), world).isDirectory())
                return say(sender, "Dunya klasoru bulunamadi.");
            if (world.equals(Bukkit.getWorlds().get(0).getName()) || world.startsWith("ww_game_"))
                return say(sender, "Ana dunya veya oyun kopyasi arena olamaz.");
            arenas.create(id, world);
            return say(sender, "Arena eklendi. /ww map tp " + id + " ile git ve ayarla.");
        }
        if (action.equals("schem")) return schematic(sender, id, extra);
        if (a == null) return say(sender, "Arena bulunamadi: " + id);
        switch (action) {
            case "info" -> {
                String problem = a.problem();
                return say(sender, id + " | dunya " + a.world + " | " + games.state(a) + " | spawn " + a.spawns.size()
                        + " | sandik " + a.chests.size() + " | max " + a.maxPlayers + " | sinir " + a.border
                        + " | zemin " + a.floorStart + "-" + a.floorMax + (problem == null ? "" : " | EKSIK: " + problem));
            }
            case "delete" -> {
                games.forget(id);
                if (Maps.IDS.contains(id)) return say(sender, maps.delete(id) ? "Silindi." : "Harita mesgul.");
                arenas.delete(id);
                return say(sender, "Kayit silindi; dunya klasorune dokunulmadi.");
            }
            case "enable" -> {
                if (maps.isBusy(id)) return say(sender, "Harita uretiliyor, bekle.");
                if (a.problem() != null) return say(sender, "Eksik: " + a.problem());
                a.enabled = true;
            }
            case "disable" -> {
                games.forget(id);
                a.enabled = false;
            }
            case "forcestart" -> {
                return say(sender, games.forceStart(id) ? "Baslatiliyor." : "En az 2 oyuncu gerekli.");
            }
            case "stop" -> {
                return say(sender, games.stop(id) ? "Durduruldu." : "Aktif oyun yok.");
            }
            case "setmaxplayers", "setfloorheight" -> {
                int value = number(extra);
                if (value == Integer.MIN_VALUE) return say(sender, "Sayi gir.");
                if (action.equals("setfloorheight")) a.floorMax = value;
                else a.maxPlayers = Math.max(2, Math.min(value, 100));
            }
            case "tp" -> {
                if (player == null) return say(sender, "Oyun icinde kullan.");
                World w = arenas.loadWorld(a.world);
                if (w == null) return say(sender, "Dunya yok.");
                player.teleport(a.center != null ? Arena.parse(w, a.center) : w.getSpawnLocation());
                return say(sender, "Isinlandin.");
            }
            case "setlobby" -> {
                if (player == null || player.getWorld().getName().equals(a.world))
                    return say(sender, "Bekleme lobisi arena dunyasinin DISINDA olmali.");
                a.waitingLobby = Arena.format(player.getLocation());
                arenas.setLocation("waiting-" + a.id, player.getLocation());
            }
            default -> {
                if (player == null || !player.getWorld().getName().equals(a.world))
                    return say(sender, "Once arena dunyasina git: /ww map tp " + id);
                if (!locationSetting(player, a, action, extra)) return say(sender, "Yapilamadi.");
            }
        }
        arenas.save();
        return say(sender, "Kaydedildi: " + action);
    }

    private boolean locationSetting(Player player, Arena a, String action, String extra) {
        Location here = player.getLocation();
        String pos = Arena.format(here);
        switch (action) {
            case "setspawn" -> {
                if (!a.spawns.contains(pos)) a.spawns.add(pos);
            }
            case "removespawn" -> {
                String nearest = a.spawns.stream()
                        .min(Comparator.comparingDouble(s -> Arena.parse(here.getWorld(), s).distanceSquared(here)))
                        .orElse(null);
                return nearest != null && a.spawns.remove(nearest);
            }
            case "setcenter" -> a.center = pos;
            case "setspectator" -> a.spectator = pos;
            case "setfloor" -> {
                a.floorStart = here.getBlockY() - 1;
                if (a.floorMax <= a.floorStart) a.floorMax = a.floorStart + 20;
            }
            case "setborder" -> {
                // Sayi verilmezse merkeze olan uzaklik kullanilir
                int value = number(extra);
                if (value == Integer.MIN_VALUE) {
                    if (a.center == null) return false;
                    Location c = Arena.parse(here.getWorld(), a.center);
                    value = (int) Math.max(Math.abs(here.getX() - c.getX()), Math.abs(here.getZ() - c.getZ()));
                }
                a.border = Math.max(5, Math.min(value, 150));
            }
            case "addchest", "removechest" -> {
                Block block = player.getTargetBlockExact(6);
                if (block == null || !(block.getState() instanceof Container)) return false;
                String chest = Arena.format(block.getLocation());
                if (action.equals("removechest")) return a.chests.remove(chest);
                if (!a.chests.contains(chest)) a.chests.add(chest);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** plugins/WoolWars/schematics/<dosya> yeni bir bos dunyaya yapistirilir. */
    private boolean schematic(CommandSender sender, String id, String fileName) {
        if (fileName == null || arenas.get(id) != null) return say(sender, "/ww map schem <yeni-isim> <dosya>");
        File folder = new File(plugin.getDataFolder(), "schematics");
        File file = new File(folder, new File(fileName).getName());
        String worldName = "ww_custom_" + id;
        if (!file.isFile()) return say(sender, "Dosya yok: " + file.getPath());
        if (new File(Bukkit.getWorldContainer(), worldName).exists()) return say(sender, "Dunya zaten var.");
        World w = new WorldCreator(worldName).generator(new VoidGenerator()).createWorld();
        if (w == null) return say(sender, "Dunya olusturulamadi.");
        try {
            Schematics.paste(file, w, 0, 64, 0);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Schematic yapistirilamadi", e);
            return say(sender, "Yapistirilamadi: " + e.getMessage());
        }
        w.save();
        arenas.create(id, worldName);
        return say(sender, "Yapistirildi (0 64 0). /ww map tp " + id);
    }

    private static int number(String text) {
        try {
            return text == null ? Integer.MIN_VALUE : Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return Integer.MIN_VALUE;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission("woolwars.admin");
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(ROOT);
            if (admin) options.addAll(ADMIN_ROOT);
        } else if (admin && args.length == 2) {
            if (args[0].equals("npc")) options.addAll(List.of("create", "remove", "setname", "sethologram", "info", "tp"));
            else if (args[0].equals("map") || args[0].equals("arena")) options.addAll(ACTIONS);
        } else if (admin && args.length == 3 && (args[0].equals("map") || args[0].equals("arena"))) {
            arenas.all().forEach(a -> options.add(a.id));
            options.addAll(Maps.IDS);
        }
        String start = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.startsWith(start)).distinct().toList();
    }
}
