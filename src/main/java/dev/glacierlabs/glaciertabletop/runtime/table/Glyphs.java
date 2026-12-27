package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.List;

public final class Glyphs {
    private static final int LETTER = 4;
    private static final int WIDE = 9;
    private static final double BOLD = 0.5;
    private static final String[] UNUSUAL = {"", "!'|¡¦", "(),.:;[]`´·¸‘’‚‹›",
            "\"-1<>Ifijlt{}¨ª°²³¹ºÌÍÎÏìíîïĪīĮįİıĺļŀłţŧſІЇіїјџ•↑↓▪♦", "", "©®µĦЉДЩщљ—", "⬢", "⚠⬤", "✔✖✦★"};

    private Glyphs() {
    }

    static int advance(int codePoint) {
        for (int width = 1; width < UNUSUAL.length; width++) {
            if (UNUSUAL[width].indexOf(codePoint) >= 0) {
                return width;
            }
        }
        return codePoint < 0x2E80 ? LETTER : WIDE;
    }

    public static double pixels(String text) {
        double total = 0;
        boolean bold = false;
        for (int at = 0; at < text.length(); ) {
            int code = code(text, at);
            if (code > 0) {
                bold = bold(text, at, bold);
                at += code;
                continue;
            }
            int point = text.codePointAt(at);
            total += advance(point) + (bold ? BOLD : 0);
            at += Character.charCount(point);
        }
        return total;
    }

    public static double width(String text, double scale) {
        return Math.max(0, pixels(text) - 1) * SpriteTransforms.PIXEL * SpriteTransforms.LETTER * scale;
    }

    public static double shrink(String text, double maxWidth, double scale) {
        double width = width(text, scale);
        return width <= maxWidth ? scale : scale * maxWidth / width;
    }

    public static String fit(String text, double maxWidth, double scale) {
        if (width(text, scale) <= maxWidth) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        for (int at = 0; at < text.length(); ) {
            int code = code(text, at);
            int step = code > 0 ? code : Character.charCount(text.codePointAt(at));
            String next = text.substring(at, at + step);
            if (code == 0 && width(out + next + "..", scale) > maxWidth) {
                break;
            }
            out.append(next);
            at += step;
        }
        return out + "..";
    }

    public static List<String> wrap(String text, double maxWidth, double scale) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && width(line + " " + word, scale) > maxWidth) {
                lines.add(line.toString());
                String codes = codes(line);
                line.setLength(0);
                line.append(codes);
            } else if (line.length() > 0) {
                line.append(' ');
            }
            line.append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private static String codes(CharSequence line) {
        String text = line.toString();
        StringBuilder active = new StringBuilder();
        for (int at = 0; at < text.length(); ) {
            int code = code(text, at);
            if (code == 0) {
                at++;
                continue;
            }
            char kind = Character.toLowerCase(text.charAt(at + 1));
            if (kind < 'k' || kind > 'o') {
                active.setLength(0);
            }
            active.append(text, at, at + code);
            at += code;
        }
        return active.toString();
    }

    private static int code(String text, int at) {
        if (text.charAt(at) != '§' || at + 1 >= text.length()) {
            return 0;
        }
        return Character.toLowerCase(text.charAt(at + 1)) == 'x' && at + 14 <= text.length() ? 14 : 2;
    }

    private static boolean bold(String text, int at, boolean now) {
        char kind = Character.toLowerCase(text.charAt(at + 1));
        return kind == 'l' || now && kind >= 'k' && kind <= 'o';
    }
}
