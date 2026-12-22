package com.skilecraft.woolwars.map.generator;

import java.util.List;
import java.util.Random;

/** Uc test haritasinin tasarimi. Ayni kimlik her zaman ayni haritayi uretir. */
public final class Maps {
    public static final List<String> IDS = List.of("wool_arena", "abandoned_castle", "sky_islands");

    private Maps() {}

    public static Blueprint create(String id) {
        return switch (id) {
            case "wool_arena" -> woolArena();
            case "abandoned_castle" -> castle();
            case "sky_islands" -> skyIslands();
            default -> throw new IllegalArgumentException("Bilinmeyen harita: " + id);
        };
    }

    /** (x,z) noktasini merkez cevresinde 90'ar derece dondurur. */
    private static int[] rot(int x, int z, int turns) {
        for (int i = 0; i < turns; i++) {
            int t = x;
            x = -z;
            z = t;
        }
        return new int[]{x, z};
    }

    private static void rfill(Blueprint b, int turns, int x1, int y1, int z1, int x2, int y2, int z2, String m) {
        int[] a = rot(x1, z1, turns);
        int[] c = rot(x2, z2, turns);
        b.fill(a[0], y1, a[1], c[0], y2, c[1], m);
    }

    private static void circleSpawns(Blueprint b, int radius, int y) {
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / 24;
            b.spawn((int) Math.round(Math.cos(angle) * radius), y, (int) Math.round(Math.sin(angle) * radius));
        }
    }

    private static Blueprint woolArena() {
        Blueprint b = new Blueprint(50, 60);
        String[] wool = {"RED_WOOL", "BLUE_WOOL", "LIME_WOOL", "YELLOW_WOOL"};
        b.fill(-50, 63, -50, 50, 63, 50, "STONE");
        for (int x = -50; x <= 50; x++)
            for (int z = -50; z <= 50; z++) {
                int quarter = x >= 0 ? (z >= 0 ? 0 : 3) : (z >= 0 ? 1 : 2);
                b.set(x, 64, z, (Math.floorDiv(x, 5) + Math.floorDiv(z, 5)) % 2 == 0 ? wool[quarter] : "WHITE_WOOL");
            }
        // Merkez: iki kademeli tepe
        b.fill(-10, 65, -10, 10, 65, 10, "SMOOTH_STONE");
        b.fill(-8, 66, -8, 8, 66, 8, "SMOOTH_STONE");
        for (int t = 0; t < 4; t++) {
            String color = wool[t];
            rfill(b, t, 50, 65, -50, 50, 69, 50, "STONE_BRICKS"); // dis duvar
            // Kose platformu ve merdiveni
            rfill(b, t, 22, 69, 22, 32, 69, 32, color);
            rfill(b, t, 22, 65, 22, 22, 68, 22, "OAK_LOG");
            rfill(b, t, 32, 65, 32, 32, 68, 32, "OAK_LOG");
            for (int i = 0; i < 5; i++) rfill(b, t, 17 + i, 65, 29, 17 + i, 65 + i, 31, "OAK_PLANKS");
            // Platformlar arasi kopru
            rfill(b, t, -21, 69, 26, 21, 69, 28, "OAK_PLANKS");
            // Siper duvarlari ve parkur sutunlari
            rfill(b, t, 14, 65, -5, 14, 67, 5, color);
            rfill(b, t, 14, 65, -1, 14, 66, 1, "AIR");
            for (int i = 0; i < 4; i++) rfill(b, t, 34 + i * 3, 65, -6, 34 + i * 3, 65 + i, -6, color);
            int[] c = rot(27, 27, t);
            b.chest(c[0], 70, c[1]);
            c = rot(6, 0, t);
            b.chest(c[0], 67, c[1]);
            c = rot(38, 12, t);
            b.chest(c[0], 65, c[1]);
        }
        b.center = new Blueprint.Pos(0, 67, 0);
        circleSpawns(b, 44, 65);
        return b;
    }

    private static Blueprint castle() {
        Blueprint b = new Blueprint(60, 56);
        Random random = new Random(1121);
        String[] ground = {"GRASS_BLOCK", "GRASS_BLOCK", "GRASS_BLOCK", "COARSE_DIRT", "MOSS_BLOCK"};
        String[] stone = {"STONE_BRICKS", "STONE_BRICKS", "MOSSY_STONE_BRICKS", "CRACKED_STONE_BRICKS"};
        for (int x = -60; x <= 60; x++)
            for (int z = -60; z <= 60; z++) {
                b.set(x, 63, z, "DIRT");
                b.set(x, 64, z, ground[random.nextInt(ground.length)]);
            }
        b.fill(-30, 58, -30, 30, 62, 30, "STONE");
        // Yeralti: hac seklinde tuneller ve merkez mahzen
        b.fill(-27, 59, -1, 27, 61, 1, "AIR");
        b.fill(-1, 59, -27, 1, 61, 27, "AIR");
        b.fill(-7, 59, -7, 7, 62, 7, "AIR");
        for (int t = 0; t < 4; t++) {
            // Tunel cikisi: disaridan asagi inen basamaklar (gizli gecit)
            for (int i = 0; i < 6; i++) {
                int floor = 58 + i;
                rfill(b, t, 22 + i, 58, -1, 22 + i, floor, 1, "COBBLESTONE");
                rfill(b, t, 22 + i, floor + 1, -1, 22 + i, 68, 1, "AIR");
            }
            // Kale duvari, kapi ve sur yolu
            for (int y = 65; y <= 71; y++)
                for (int i = -18; i <= 18; i++) {
                    int[] p = rot(18, i, t);
                    b.set(p[0], y, p[1], stone[random.nextInt(stone.length)]);
                }
            rfill(b, t, 18, 65, -2, 18, 68, 2, "AIR");
            rfill(b, t, 16, 70, -17, 17, 70, 17, "SPRUCE_PLANKS");
            for (int i = 0; i < 6; i++) rfill(b, t, 15, 65, 14 - i, 15, 65 + i, 14 - i, "COBBLESTONE");
            rfill(b, t, 15, 70, 5, 15, 70, 9, "SPRUCE_PLANKS");
            // Kose kulesi (yikik)
            for (int y = 65; y <= 77; y++)
                for (int x = 17; x <= 23; x++)
                    for (int z = 17; z <= 23; z++) {
                        boolean edge = x == 17 || x == 23 || z == 17 || z == 23;
                        if (!edge || (y > 73 && random.nextInt(3) == 0)) continue;
                        int[] p = rot(x, z, t);
                        b.set(p[0], y, p[1], stone[random.nextInt(stone.length)]);
                    }
            rfill(b, t, 17, 65, 19, 17, 67, 21, "AIR");
            rfill(b, t, 19, 71, 17, 21, 72, 17, "AIR");
            // Sandik odasi ve dis savunma noktasi
            rfill(b, t, 7, 65, 7, 13, 68, 13, "COBBLESTONE");
            rfill(b, t, 8, 65, 8, 12, 67, 12, "AIR");
            rfill(b, t, 7, 65, 9, 7, 66, 11, "AIR");
            rfill(b, t, 38, 65, -8, 38, 66, -3, "MOSSY_COBBLESTONE");
            rfill(b, t, 38, 65, 3, 38, 66, 8, "MOSSY_COBBLESTONE");
            int[] c = rot(11, 11, t);
            b.chest(c[0], 65, c[1]);
            c = rot(21, 21, t);
            b.chest(c[0], 65, c[1]);
            c = rot(40, 6, t);
            b.chest(c[0], 65, c[1]);
            c = rot(5, 5, t);
            b.chest(c[0], 59, c[1]);
        }
        b.center = new Blueprint.Pos(0, 65, 0);
        circleSpawns(b, 50, 65);
        return b;
    }

    private static void island(Blueprint b, int cx, int top, int cz, int radius) {
        b.disc(cx, top, cz, radius, "GRASS_BLOCK");
        b.disc(cx, top - 1, cz, radius - 1, "DIRT");
        for (int d = 2; radius - d >= 1; d++) b.disc(cx, top - d, cz, radius - d, "STONE");
    }

    /** Iki nokta arasinda 3 blok genisliginde, yuksekligi kademeli degisen kopru. */
    private static void bridge(Blueprint b, int x1, int y1, int z1, int x2, int y2, int z2) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1)) * 2;
        for (int i = 0; i <= steps; i++) {
            double f = (double) i / steps;
            int x = (int) Math.round(x1 + (x2 - x1) * f);
            int y = (int) Math.round(y1 + (y2 - y1) * f);
            int z = (int) Math.round(z1 + (z2 - z1) * f);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    b.fill(x + dx, y + 1, z + dz, x + dx, y + 3, z + dz, "AIR");
                    b.set(x + dx, y, z + dz, "OAK_PLANKS");
                }
        }
    }

    private static Blueprint skyIslands() {
        Blueprint b = new Blueprint(60, 55);
        int[][] outer = {{44, 0}, {31, 31}, {0, 44}, {-31, 31}, {-44, 0}, {-31, -31}, {0, -44}, {31, -31}};
        island(b, 0, 70, 0, 18);
        for (int i = 0; i < 8; i++) island(b, outer[i][0], i % 2 == 0 ? 70 : 73, outer[i][1], 9);
        // Halka ve merkez kopruleri
        for (int i = 0; i < 8; i++) {
            int[] a = outer[i];
            int[] c = outer[(i + 1) % 8];
            bridge(b, a[0], i % 2 == 0 ? 70 : 73, a[1], c[0], i % 2 == 0 ? 73 : 70, c[1]);
            if (i % 2 == 0) bridge(b, a[0], 70, a[1], 0, 70, 0);
        }
        for (int t = 0; t < 4; t++) {
            // Riskli atlama adaciklari ve yuksek seyir platformu
            int[] p = rot(25, 11, t);
            island(b, p[0], 71, p[1], 2);
            rfill(b, t, 8, 75, 8, 12, 75, 12, "QUARTZ_BLOCK");
            for (int i = 0; i < 4; i++) rfill(b, t, 4 + i, 71, 10, 4 + i, 71 + i, 10, "QUARTZ_BLOCK");
            int[] c = rot(10, 10, t);
            b.chest(c[0], 76, c[1]);
            c = rot(5, 0, t);
            b.chest(c[0], 71, c[1]);
        }
        for (int i = 0; i < 8; i++) {
            int x = outer[i][0], z = outer[i][1], y = i % 2 == 0 ? 71 : 74;
            b.chest(x + 4, y, z + 4);
            b.spawn(x - 5, y, z + 3);
            b.spawn(x + 3, y, z - 5);
            b.spawn(x - 4, y, z - 4);
        }
        b.center = new Blueprint.Pos(0, 71, 0);
        return b;
    }
}
