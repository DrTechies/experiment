package roundmobs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Redraws each box of a mob model with rounded edges, keeping its texture. */
public final class Rounder {
    private static final float RADIUS = 1.8f; // in model pixels
    private static final Map<Object, float[][][]> CACHE = new WeakHashMap<>();
    private static boolean broken, reported;

    public static boolean draw(Object cube, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        if (broken) return false;
        float[][][] quads;
        try {
            quads = CACHE.get(cube);
            if (quads == null) CACHE.put(cube, quads = build(read(cube)));
        } catch (Throwable t) {
            broken = true; // leave the game's normal boxes alone
            System.err.println("[RoundMobs] could not read model boxes: " + t);
            return false;
        }
        if (quads.length == 0) return false;
        if (!reported) {
            reported = true;
            System.out.println("[RoundMobs] rounding is active");
        }
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (float[][] quad : quads)
            for (float[] v : quad) {
                pose.pose().transformPosition(v[0], v[1], v[2], p);
                pose.transformNormal(v[5], v[6], v[7], n);
                buffer.addVertex(p.x(), p.y(), p.z(), color, v[3], v[4], overlay, light, n.x(), n.y(), n.z());
            }
        return true;
    }

    /** Reads the box's faces as arrays of {x, y, z, u, v} corners. */
    private static List<float[][]> read(Object cube) throws Exception {
        for (Field f : cube.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !f.getType().isArray() || !f.getType().getComponentType().isRecord()) continue;
            f.setAccessible(true);
            Object polygons = f.get(cube);
            List<float[][]> faces = new ArrayList<>();
            for (int i = 0; i < Array.getLength(polygons); i++) {
                Object polygon = Array.get(polygons, i);
                for (RecordComponent c : polygon.getClass().getRecordComponents()) {
                    if (!c.getType().isArray()) continue;
                    c.getAccessor().setAccessible(true);
                    Object vertices = c.getAccessor().invoke(polygon);
                    float[][] face = new float[Array.getLength(vertices)][];
                    for (int j = 0; j < face.length; j++) face[j] = corner(Array.get(vertices, j));
                    if (face.length == 4) faces.add(face);
                }
            }
            return faces;
        }
        throw new IllegalStateException("no faces found");
    }

    private static float[] corner(Object vertex) throws Exception {
        float[] out = new float[5];
        int at = 0;
        for (RecordComponent c : vertex.getClass().getRecordComponents()) {
            c.getAccessor().setAccessible(true);
            Object value = c.getAccessor().invoke(vertex);
            if (value instanceof Vector3fc v) {
                out[at++] = v.x(); out[at++] = v.y(); out[at++] = v.z();
            } else if (value instanceof Float f && at < 5) out[at++] = f;
        }
        if (at != 5) throw new IllegalStateException("unexpected vertex layout");
        return out;
    }

    /** Splits each face into a grid and pulls the edges inwards onto a rounded box. */
    static float[][][] build(List<float[][]> faces) {
        float[] min = {1e9f, 1e9f, 1e9f}, max = {-1e9f, -1e9f, -1e9f};
        for (float[][] face : faces)
            for (float[] v : face)
                for (int a = 0; a < 3; a++) {
                    min[a] = Math.min(min[a], v[a]);
                    max[a] = Math.max(max[a], v[a]);
                }
        float thinnest = Math.min(max[0] - min[0], Math.min(max[1] - min[1], max[2] - min[2])) / 2;
        if (thinnest < 0.4f) return new float[0][][]; // flat pieces stay as they are
        float radius = Math.min(RADIUS, thinnest * 0.75f);

        List<float[][]> out = new ArrayList<>();
        for (float[][] f : faces) {
            float[] across = steps(distance(f[0], f[1]), radius), down = steps(distance(f[0], f[3]), radius);
            for (int i = 0; i + 1 < across.length; i++)
                for (int j = 0; j + 1 < down.length; j++)
                    out.add(new float[][] {
                        point(f, across[i], down[j], min, max, radius), point(f, across[i + 1], down[j], min, max, radius),
                        point(f, across[i + 1], down[j + 1], min, max, radius), point(f, across[i], down[j + 1], min, max, radius)});
        }
        return out.toArray(new float[0][][]);
    }

    private static float distance(float[] a, float[] b) {
        return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static float[] steps(float length, float radius) {
        float e = Math.min(0.45f, radius / Math.max(length, 0.001f));
        return new float[] {0, e * 0.4f, e, 0.5f, 1 - e, 1 - e * 0.4f, 1};
    }

    /** Returns {x, y, z (in blocks), u, v, nx, ny, nz}. */
    private static float[] point(float[][] f, float s, float t, float[] min, float[] max, float radius) {
        float[] r = new float[8];
        for (int a = 0; a < 5; a++) {
            float top = f[0][a] + (f[1][a] - f[0][a]) * s, bottom = f[3][a] + (f[2][a] - f[3][a]) * s;
            r[a] = top + (bottom - top) * t;
        }
        float[] inner = new float[3], d = new float[3];
        float len = 0;
        for (int a = 0; a < 3; a++) {
            inner[a] = Math.max(min[a] + radius, Math.min(max[a] - radius, r[a]));
            d[a] = r[a] - inner[a];
            len += d[a] * d[a];
        }
        len = (float) Math.sqrt(len);
        for (int a = 0; a < 3; a++) {
            r[5 + a] = len > 0 ? d[a] / len : 0;
            r[a] = (len > 0 ? inner[a] + r[5 + a] * radius : r[a]) / 16;
        }
        return r;
    }
}
