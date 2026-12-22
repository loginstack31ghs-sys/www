package com.skilecraft.woolwars.scoreboard;

import com.skilecraft.woolwars.utilities.Text;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

public final class Boards {
    private Boards() {}

    public static void show(Player player, String title, List<String> lines, Object... replacements) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = board.registerNewObjective("ww", Criteria.DUMMY, Text.color(title));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        int score = Math.min(lines.size(), 15);
        for (int i = 0; i < score; i++) {
            // Sondaki renk kodu ayni metinli satirlari benzersiz yapar
            String line = Text.color(Text.fill(lines.get(i), replacements)) + ChatColor.values()[i] + "§r";
            o.getScore(line).setScore(score - i);
        }
        player.setScoreboard(board);
    }

    public static void clear(Player player) {
        player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }
}
