import com.skilecraft.woolwars.map.generator.Blueprint;
import com.skilecraft.woolwars.map.generator.Blueprint.Pos;
import com.skilecraft.woolwars.map.generator.Maps;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Spawn/sandik gecerliligi ve yuruyerek erisilebilirlik testi. */
public class BlueprintCheck {
    static boolean solid(Blueprint b, int x, int y, int z) { return b.blocks.containsKey(new Pos(x, y, z)); }

    static boolean stand(Blueprint b, int x, int y, int z) {
        return solid(b, x, y - 1, z) && !solid(b, x, y, z) && !solid(b, x, y + 1, z);
    }

    public static void main(String[] args) {
        int failures = 0;
        for (String id : Maps.IDS) {
            Blueprint b = Maps.create(id);
            Set<Pos> seen = new HashSet<>();
            ArrayDeque<Pos> queue = new ArrayDeque<>();
            seen.add(b.spawns.get(0));
            queue.add(b.spawns.get(0));
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!queue.isEmpty()) {
                Pos p = queue.poll();
                for (int[] d : dirs) {
                    int x = p.x() + d[0], z = p.z() + d[1];
                    // en fazla 1 blok yukari, 3 blok asagi; atlama sayilmaz
                    for (int dy = 1; dy >= -3; dy--) {
                        if (dy == 1 && solid(b, p.x(), p.y() + 2, p.z())) continue;
                        Pos n = new Pos(x, p.y() + dy, z);
                        if (stand(b, x, n.y(), z) && seen.add(n)) queue.add(n);
                    }
                }
            }
            long badSpawns = b.spawns.stream().filter(s -> !stand(b, s.x(), s.y(), s.z()) || !seen.contains(s)).count();
            long badChests = b.chests.stream().filter(c -> {
                if (!"CHEST".equals(b.blocks.get(c)) || solid(b, c.x(), c.y() + 1, c.z())) return true;
                for (int[] d : dirs)
                    for (int dy = -1; dy <= 1; dy++)
                        if (seen.contains(new Pos(c.x() + d[0], c.y() + dy, c.z() + d[1]))) return false;
                System.out.println("  erisilemeyen sandik " + c);
                return true;
            }).count();
            boolean ok = badSpawns == 0 && badChests == 0 && b.spawns.size() == 24
                    && new HashSet<>(b.spawns).size() == 24 && b.blocks.equals(Maps.create(id).blocks);
            System.out.printf("%s: %d blok, %d spawn (%d hatali), %d sandik (%d hatali) %s%n", id,
                    b.blocks.size(), b.spawns.size(), badSpawns, b.chests.size(), badChests, ok ? "OK" : "HATA");
            if (!ok) failures++;
        }
        if (failures > 0) System.exit(1);
    }
}
