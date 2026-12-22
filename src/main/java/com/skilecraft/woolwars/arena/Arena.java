package com.skilecraft.woolwars.arena;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;

/** Bir arenanin kalici ayarlari. Koordinatlar "x,y,z" metnidir. */
public final class Arena {
    public final String id;
    public String world;
    public boolean enabled;
    public int maxPlayers = 24;
    public int border = 50;
    public int floorStart = 50;
    public int floorMax = 80;
    public String center;
    public String spectator;
    public String waitingLobby;
    public final List<String> spawns = new ArrayList<>();
    public final List<String> chests = new ArrayList<>();

    public Arena(String id, String world) {
        this.id = id;
        this.world = world;
    }

    public static String format(Location l) {
        return l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ();
    }

    public static Location parse(World world, String text) {
        String[] p = text.split(",");
        return new Location(world, Integer.parseInt(p[0].trim()) + 0.5, Integer.parseInt(p[1].trim()),
                Integer.parseInt(p[2].trim()) + 0.5);
    }

    /** Eksik ayar varsa aciklamasi, yoksa null. */
    public String problem() {
        if (center == null) return "merkez ayarlanmamis (setcenter)";
        if (spawns.size() < 2) return "en az 2 spawn gerekli (setspawn)";
        if (border < 5) return "sinir cok kucuk (setborder)";
        if (floorMax <= floorStart) return "zemin yuksekligi baslangictan buyuk olmali (setfloorheight)";
        return null;
    }
}
