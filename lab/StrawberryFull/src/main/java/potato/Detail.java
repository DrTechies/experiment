package potato;

import java.awt.image.BufferedImage;

/** Turns a tiny block texture into a detailed one. Every pattern wraps, so blocks still tile. */
public final class Detail {
    private Detail() {}

    enum Kind { PLANKS, BARK, RINGS, STONE, SOIL, LEAVES, PLAIN }

    static Kind kind(String n) {
        if (n.endsWith("_log_top") || n.endsWith("_stem_top")) return Kind.RINGS;
        if (n.endsWith("_planks")) return Kind.PLANKS;
        if (n.endsWith("_log") || n.endsWith("_stem")) return Kind.BARK;
        if (n.endsWith("leaves")) return Kind.LEAVES;
        if (n.contains("dirt") || n.contains("sand") || n.contains("gravel") || n.contains("grass_block")
                || n.contains("mud") || n.contains("clay") || n.contains("snow")) return Kind.SOIL;
        if (n.contains("stone") || n.contains("ore") || n.contains("slate") || n.contains("granite")
                || n.contains("diorite") || n.contains("andesite") || n.contains("brick")
                || n.contains("basalt") || n.contains("tuff") || n.contains("netherrack")) return Kind.STONE;
        return Kind.PLAIN;
    }

    private static double hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    /** Smooth noise on a px-by-py grid over the whole texture; u and v run 0..1 and wrap. */
    private static double noise(double u, double v, int px, int py, int seed) {
        double x = u * px, y = v * py;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int x0 = Math.floorMod(ix, px), x1 = Math.floorMod(ix + 1, px);
        int y0 = Math.floorMod(iy, py), y1 = Math.floorMod(iy + 1, py);
        double top = hash(x0, y0, seed) * (1 - fx) + hash(x1, y0, seed) * fx;
        double bottom = hash(x0, y1, seed) * (1 - fx) + hash(x1, y1, seed) * fx;
        return top * (1 - fy) + bottom * fy;
    }

    /** Surface height around 0; positive sticks out. */
    private static double height(Kind kind, double u, double v) {
        double fine = noise(u, v, 128, 128, 1) - 0.5;
        double mid = noise(u, v, 32, 32, 2) - 0.5;
        switch (kind) {
            case PLANKS: {
                double warp = noise(u, v, 4, 8, 3) * 3.0 + noise(u, v, 16, 16, 4) * 0.6;
                double grain = Math.sin((v * 28 + warp) * Math.PI * 2);
                double seam = (v * 4) % 1.0 < 0.05 ? -1.4 : 0;      // gap between boards
                double streak = noise(u, v, 6, 128, 5) - 0.5;
                return grain * 0.22 + streak * 0.7 + seam + fine * 0.15;
            }
            case BARK: {
                double warp = noise(u, v, 8, 4, 6) * 0.9 + noise(u, v, 32, 16, 16) * 0.35;
                double ridge = Math.pow(Math.abs(Math.sin((u * 8 + warp) * Math.PI)), 0.5);
                double split = noise(u, v, 16, 12, 7) < 0.22 ? -0.45 : 0;   // short breaks across the ridges
                double fibre = noise(u, v, 96, 12, 17) - 0.5;
                return ridge * 1.5 - 1.0 + split * ridge + fibre * 0.8 + fine * 0.3;
            }
            case RINGS: {
                double dx = u - 0.5, dy = v - 0.5;
                double d = Math.max(Math.abs(dx), Math.abs(dy)) * 0.6 + Math.hypot(dx, dy) * 0.4;
                double ring = Math.sin((d * 16 + noise(u, v, 8, 8, 8) * 0.9) * Math.PI * 2);
                return ring * 0.45 + fine * 0.3;
            }
            case STONE: {
                double a = noise(u, v, 4, 4, 9) + 0.12 * noise(u, v, 40, 40, 10);
                double crack = Math.abs(a - 0.56) < 0.007 && noise(u, v, 5, 5, 18) > 0.55 ? -0.8 : 0;
                double pit = noise(u, v, 48, 48, 11) < 0.16 ? -0.6 : 0;
                return (noise(u, v, 10, 10, 12) - 0.5) * 0.9 + mid * 0.6 + fine * 0.5 + crack + pit;
            }
            case SOIL: {
                double pebble = Math.max(0, noise(u, v, 30, 30, 13) - 0.6) * 3.5;
                return pebble + mid * 0.7 + fine * 0.9;
            }
            case LEAVES: {
                double vein = Math.abs(noise(u, v, 18, 18, 14) - 0.5) < 0.04 ? 0.7 : 0;
                return (noise(u, v, 24, 24, 15) - 0.5) * 1.8 + vein + fine * 0.3;
            }
            default:
                return mid * 0.3 + fine * 0.35;
        }
    }

    public static BufferedImage enhance(BufferedImage src, String name, int size) {
        Kind kind = kind(name);
        int w = src.getWidth(), h = src.getHeight();
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        // how far the pixel borders wander, so squares stop looking like squares
        double wander = kind == Kind.PLAIN ? 0.15 : kind == Kind.PLANKS ? 0.45 : 0.9;
        double[] map = new double[size * size];
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
                map[y * size + x] = height(kind, (x + 0.5) / size, (y + 0.5) / size);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double u = (x + 0.5) / size, v = (y + 0.5) / size;
                double sx = u * w + (noise(u, v, 24, 24, 20) - 0.5) * 2 * wander;
                double sy = v * h + (noise(u, v, 24, 24, 21) - 0.5) * 2 * wander;
                if (kind == Kind.PLANKS) sy = v * h; // boards stay straight
                double px = sx - 0.5, py = sy - 0.5;
                int x0 = (int) Math.floor(px), y0 = (int) Math.floor(py);
                double fx = Math.max(0, Math.min(1, (px - x0 - 0.5) * 1.6 + 0.5));
                double fy = Math.max(0, Math.min(1, (py - y0 - 0.5) * 1.6 + 0.5));
                int here = src.getRGB(Math.floorMod((int) Math.floor(sx), w), Math.floorMod((int) Math.floor(sy), h));
                int alpha = here >>> 24;
                if (alpha == 0) continue;
                double r = 0, g = 0, b = 0;
                for (int j = 0; j < 2; j++) {
                    for (int i = 0; i < 2; i++) {
                        int c = src.getRGB(Math.floorMod(x0 + i, w), Math.floorMod(y0 + j, h));
                        if (c >>> 24 == 0) c = here;
                        double weight = (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fy : fy);
                        r += (c >> 16 & 255) * weight;
                        g += (c >> 8 & 255) * weight;
                        b += (c & 255) * weight;
                    }
                }
                // light from the top left across the height map
                int step = Math.max(1, size / 128);
                double slope = map[y * size + x]
                        - map[Math.floorMod(y - step, size) * size + Math.floorMod(x - step, size)];
                double light = 1 + map[y * size + x] * 0.16 + slope * 0.28;
                light = Math.max(0.45, Math.min(1.5, light));
                out.setRGB(x, y, alpha << 24 | clamp(r * light) << 16 | clamp(g * light) << 8 | clamp(b * light));
            }
        }
        return out;
    }

    private static int clamp(double v) {
        return v < 0 ? 0 : v > 255 ? 255 : (int) v;
    }
}
