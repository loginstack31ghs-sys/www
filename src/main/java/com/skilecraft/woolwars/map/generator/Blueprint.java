package com.skilecraft.woolwars.map.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bir haritanin Bukkit'ten bagimsiz plani. Listede olmayan her konum havadir. */
public final class Blueprint {
    public record Pos(int x, int y, int z) {}

    public final Map<Pos, String> blocks = new LinkedHashMap<>();
    public final List<Pos> spawns = new ArrayList<>();
    public final List<Pos> chests = new ArrayList<>();
    public final int half;
    public final int floorStart;
    public Pos center;

    Blueprint(int half, int floorStart) {
        this.half = half;
        this.floorStart = floorStart;
    }

    void set(int x, int y, int z, String material) {
        if (Math.abs(x) > half || Math.abs(z) > half) return;
        if (material.equals("AIR")) blocks.remove(new Pos(x, y, z));
        else blocks.put(new Pos(x, y, z), material);
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, String material) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(x, y, z, material);
    }

    void disc(int cx, int y, int cz, int radius, String material) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++)
                if (x * x + z * z <= radius * radius) set(cx + x, y, cz + z, material);
    }

    /** y: oyuncunun ayaklarinin duracagi seviye. */
    void spawn(int x, int y, int z) {
        fill(x, y, z, x, y + 1, z, "AIR");
        if (!blocks.containsKey(new Pos(x, y - 1, z))) set(x, y - 1, z, "STONE_BRICKS");
        spawns.add(new Pos(x, y, z));
    }

    void chest(int x, int y, int z) {
        set(x, y, z, "CHEST");
        set(x, y + 1, z, "AIR");
        if (!blocks.containsKey(new Pos(x, y - 1, z))) set(x, y - 1, z, "STONE_BRICKS");
        chests.add(new Pos(x, y, z));
    }
}
