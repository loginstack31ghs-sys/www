package com.skilecraft.woolwars.utilities;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Text {
    private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");

    private Text() {}

    /** & kodlarini ve &#RRGGBB renklerini cevirir. */
    public static String color(String input) {
        if (input == null) return "";
        Matcher m = HEX.matcher(input);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            StringBuilder code = new StringBuilder("§x");
            for (char c : m.group(1).toCharArray()) code.append('§').append(c);
            m.appendReplacement(out, code.toString());
        }
        m.appendTail(out);
        return out.toString().replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
    }

    /** replacements: "%x%", deger, ... */
    public static String fill(String input, Object... replacements) {
        for (int i = 0; i + 1 < replacements.length; i += 2)
            input = input.replace(String.valueOf(replacements[i]), String.valueOf(replacements[i + 1]));
        return input;
    }
}
