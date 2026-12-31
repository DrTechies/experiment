package drawntolife;

import java.util.ArrayList;
import java.util.List;

/** A sketch: coloured strokes on a 100 x 100 canvas, y pointing down. Stored as "colour,x y x y;colour,..." */
public record Drawing(List<Stroke> strokes) {
    public static final int[] INK = {0xFF1B1B20, 0xFFD13B30, 0xFF2F62D9, 0xFF3CA443, 0xFFF2C230, 0xFF8B5A33};
    public static final String[] INK_NAME = {"black", "red", "blue", "green", "yellow", "brown"};
    public static final int MAX_POINTS = 600, MAX_LENGTH = 6000;

    public record Stroke(int color, List<int[]> points) {}

    public String encode() {
        StringBuilder out = new StringBuilder();
        for (Stroke s : strokes) {
            if (out.length() > 0) out.append(';');
            out.append(s.color).append(',');
            for (int i = 0; i < s.points.size(); i++) {
                if (i > 0) out.append(' ');
                out.append(s.points.get(i)[0]).append(' ').append(s.points.get(i)[1]);
            }
        }
        return out.toString();
    }

    /** Never throws: bad or oversized input from the network just gives fewer strokes. */
    public static Drawing decode(String text) {
        List<Stroke> strokes = new ArrayList<>();
        if (text == null || text.length() > MAX_LENGTH) return new Drawing(strokes);
        int total = 0;
        for (String part : text.split(";")) {
            String[] halves = part.split(",");
            if (halves.length != 2) continue;
            try {
                int color = Math.floorMod(Integer.parseInt(halves[0]), INK.length);
                String[] n = halves[1].split(" ");
                List<int[]> points = new ArrayList<>();
                for (int i = 0; i + 1 < n.length && total < MAX_POINTS; i += 2, total++) {
                    points.add(new int[] {Math.clamp(Integer.parseInt(n[i]), 0, 99), Math.clamp(Integer.parseInt(n[i + 1]), 0, 99)});
                }
                if (!points.isEmpty()) strokes.add(new Stroke(color, points));
            } catch (NumberFormatException e) {
                // skip the broken stroke
            }
        }
        return new Drawing(strokes);
    }

    /** The colour used for the most points: it decides how a creature behaves. */
    public int mainColor() {
        int[] count = new int[INK.length];
        for (Stroke s : strokes) count[s.color] += s.points.size();
        int best = 0;
        for (int i = 1; i < count.length; i++) if (count[i] > count[best]) best = i;
        return best;
    }

    /** {minX, minY, maxX, maxY} */
    public int[] bounds() {
        int[] b = {99, 99, 0, 0};
        for (Stroke s : strokes) for (int[] p : s.points) {
            b[0] = Math.min(b[0], p[0]); b[1] = Math.min(b[1], p[1]);
            b[2] = Math.max(b[2], p[0]); b[3] = Math.max(b[3], p[1]);
        }
        return b;
    }
}
