package potato;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Blood as a liquid: it spurts in connected strands, lands as ragged splats that run together into pools,
 * sticks to walls and drips down them, clouds in water, and darkens as it dries.
 */
final class BloodFx {
    private static final int MAX_DROPS = 1600, MAX_STAINS = 700, LIFE = 2400, POINTS = 20;
    private static final Vector3f SUN = new Vector3f(-0.35f, 0.85f, -0.4f).normalize();

    private static final class Drop {
        int age;
        double x, y, z, px, py, pz, vx, vy, vz;
        float size;
        Drop next; // the drop that left the wound just after this one: they stay joined until pulled apart
        boolean gone;
    }

    private static final class Stain {
        int age, life = LIFE;
        double x, y, z;
        float size, stretch = 1, cos = 1, sin;
        float[] edge = new float[POINTS];
        float phase = random.nextFloat() * 6.28f; // where this puddle's lobes sit
        Direction face = Direction.UP;
        boolean water;
        BlockPos block;                  // what it sits on
        double minA, maxA, minB, maxB;   // surface limits, so nothing hangs over a ledge
        float drip, dripTo;              // wall stains only
    }

    private static final class Gush {
        double x, y, z;
        float dx, dz;
        int age, ticks;
        boolean follow;
        Vec3[] aim;
        Drop[] last;
    }

    private static final List<Drop> drops = new ArrayList<>();
    private static final List<Stain> stains = new ArrayList<>();
    private static final List<Gush> gushes = new ArrayList<>();
    private static final RandomSource random = RandomSource.create();

    static int count() {
        return drops.size() + stains.size();
    }

    static boolean isEmpty() {
        return drops.isEmpty() && stains.isEmpty();
    }

    static void clear() {
        drops.clear();
        stains.clear();
        gushes.clear();
    }

    private static double jitter(double amount) {
        return (random.nextDouble() - 0.5) * 2 * amount;
    }

    static void start(Blood.Spray spray) {
        Gush g = new Gush();
        g.x = spray.x();
        g.y = spray.y();
        g.z = spray.z();
        g.dx = spray.dx();
        g.dz = spray.dz();
        g.ticks = Math.min(26, 5 + spray.amount() / 7);
        int strands = Math.min(8, 3 + spray.amount() / 35);
        g.aim = new Vec3[strands];
        g.last = new Drop[strands];
        boolean aimed = g.dx != 0 || g.dz != 0;
        for (int i = 0; i < strands; i++) {
            if (aimed) g.aim[i] = new Vec3(g.dx * 0.1 + jitter(0.07), 0.07 + random.nextDouble() * 0.14, g.dz * 0.1 + jitter(0.07));
            else g.aim[i] = new Vec3(jitter(0.14), 0.08 + random.nextDouble() * 0.2, jitter(0.14));
        }
        var player = Minecraft.getInstance().player;
        if (player != null && player.distanceToSqr(g.x, player.getY(), g.z) < 1.0 && Math.abs(g.y - player.getY()) < 2) {
            g.follow = true; // our own wound moves with us
            g.x -= player.getX();
            g.y -= player.getY();
            g.z -= player.getZ();
        }
        gushes.add(g);
        for (int i = 0; i < spray.amount(); i++) {
            Vec3 aim = g.aim[random.nextInt(strands)];
            add(spray.x() + jitter(0.08), spray.y() + jitter(0.08), spray.z() + jitter(0.08),
                    aim.x + jitter(0.07), aim.y + jitter(0.09), aim.z + jitter(0.07),
                    0.007f + random.nextFloat() * random.nextFloat() * 0.022f);
        }
    }

    private static Drop add(double x, double y, double z, double vx, double vy, double vz, float size) {
        if (drops.size() >= MAX_DROPS) drops.remove(0).gone = true;
        Drop d = new Drop();
        d.x = d.px = x;
        d.y = d.py = y;
        d.z = d.pz = z;
        d.vx = vx;
        d.vy = vy;
        d.vz = vz;
        d.size = size;
        drops.add(d);
        return d;
    }

    static void tick(ClientLevel level, Vec3 player) {
        for (Iterator<Drop> it = drops.iterator(); it.hasNext(); ) {
            Drop d = it.next();
            if (step(level, d)) {
                d.gone = true;
                it.remove();
            }
        }
        for (Iterator<Gush> it = gushes.iterator(); it.hasNext(); ) {
            Gush g = it.next();
            double x = g.x, y = g.y, z = g.z;
            if (g.follow) {
                x += player.x;
                y += player.y;
                z += player.z;
            }
            if (g.age < g.ticks) {
                // heartbeat: pressure rises and falls, and dies away
                double pressure = (0.75 + 0.35 * Math.sin(g.age * 1.5)) * (1.0 - 0.5 * g.age / g.ticks);
                for (int i = 0; i < g.aim.length; i++) {
                    Vec3 v = g.aim[i].scale(pressure);
                    for (int half = 1; half >= 0; half--) { // front one first, so the strand stays in order
                        double back = half * 0.5;
                        Drop d = add(x + v.x * back, y + v.y * back, z + v.z * back,
                                v.x + jitter(0.006), v.y + jitter(0.006), v.z + jitter(0.006),
                                (float) (0.017 + 0.016 * pressure + jitter(0.003)));
                        if (g.last[i] != null) g.last[i].next = d;
                        g.last[i] = random.nextFloat() < 0.04f ? null : d; // now and then the strand snaps
                    }
                }
            } else if (g.follow && g.age % 6 == 0) {
                add(x + jitter(0.05), y, z + jitter(0.05), 0, -0.02, 0, 0.018f); // the wound keeps dripping
            }
            if (++g.age > g.ticks + (g.follow ? 70 : 0)) it.remove();
        }
        for (Iterator<Stain> it = stains.iterator(); it.hasNext(); ) {
            Stain s = it.next();
            if (s.drip < s.dripTo) s.drip = Math.min(s.dripTo, s.drip + 0.0015f + (s.dripTo - s.drip) * 0.025f);
            boolean loose = false;
            if (s.age % 10 == 9) {
                if (s.water) loose = level.getFluidState(s.block).isEmpty();
                else loose = level.getBlockState(s.block).getCollisionShape(level, s.block).isEmpty();
            }
            if (loose || ++s.age > s.life) it.remove();
        }
    }

    private static boolean step(ClientLevel level, Drop d) {
        d.px = d.x;
        d.py = d.y;
        d.pz = d.z;
        d.vy -= 0.035;
        double nx = d.x + d.vx, ny = d.y + d.vy, nz = d.z + d.vz;
        if (++d.age > 200) return true;
        for (int part = 1; part <= 4; part++) { // along the path, so nothing slips through thin blocks
            double t = part / 4.0;
            double x = d.x + (nx - d.x) * t, y = d.y + (ny - d.y) * t, z = d.z + (nz - d.z) * t;
            BlockPos pos = BlockPos.containing(x, y, z);
            FluidState fluid = level.getFluidState(pos);
            if (!fluid.isEmpty() && y <= pos.getY() + fluid.getHeight(level, pos)) {
                cloud(pos, x, pos.getY() + fluid.getHeight(level, pos) + 0.012, z, d.size);
                return true;
            }
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double x0 = pos.getX() + shape.min(Direction.Axis.X), x1 = pos.getX() + shape.max(Direction.Axis.X);
            double y0 = pos.getY() + shape.min(Direction.Axis.Y), y1 = pos.getY() + shape.max(Direction.Axis.Y);
            double z0 = pos.getZ() + shape.min(Direction.Axis.Z), z1 = pos.getZ() + shape.max(Direction.Axis.Z);
            if (x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1) continue;
            if (d.py >= y1 - 0.02) floor(level, d, pos, x, y1, z);
            else if (d.px <= x0) wall(level, d, pos, Direction.WEST, x0, y, z);
            else if (d.px >= x1) wall(level, d, pos, Direction.EAST, x1, y, z);
            else if (d.pz <= z0) wall(level, d, pos, Direction.NORTH, x, y, z0);
            else if (d.pz >= z1) wall(level, d, pos, Direction.SOUTH, x, y, z1);
            return true;
        }
        d.x = nx;
        d.y = ny;
        d.z = nz;
        return false;
    }

    private static Stain stain(BlockPos pos, double x, double y, double z, float size) {
        if (stains.size() >= MAX_STAINS) stains.remove(0);
        Stain s = new Stain();
        s.block = pos.immutable();
        s.x = x;
        s.y = y;
        s.z = z;
        s.size = size;
        for (int i = 0; i < POINTS; i++) s.edge[i] = 0.82f + random.nextFloat() * 0.34f;
        stains.add(s);
        return s;
    }

    private static boolean solidTop(ClientLevel level, BlockPos pos, double top) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty() || Math.abs(pos.getY() + shape.max(Direction.Axis.Y) - top) > 0.01) return false;
        return level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    private static void floor(ClientLevel level, Drop d, BlockPos pos, double x, double top, double z) {
        // land in an existing puddle: it swells instead of stacking another spot
        for (int i = stains.size() - 1; i >= 0; i--) {
            Stain s = stains.get(i);
            if (s.water || s.face != Direction.UP || Math.abs(s.y - top) > 0.02) continue;
            double dx = x - s.x, dz = z - s.z, reach = s.size * 0.95 + d.size;
            if (dx * dx + dz * dz > reach * reach) continue;
            float added = d.size * 2.4f;
            s.size = Math.min(0.42f, (float) Math.sqrt(s.size * s.size + added * added * 0.55f));
            s.stretch += (1 - s.stretch) * 0.12f;
            s.x += dx * 0.07;
            s.z += dz * 0.07;
            int at = (int) Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI * 2) * POINTS), (long) POINTS);
            s.edge[at] = Math.min(1.3f, s.edge[at] + 0.07f); // bulges toward where the drop came in
            s.age = Math.min(s.age, 200);
            absorb(s);
            return;
        }
        Stain s = stain(pos, x, top, z, d.size * 2.8f + 0.012f);
        double speed = Math.sqrt(d.vx * d.vx + d.vz * d.vz);
        if (speed > 0.01) {
            s.cos = (float) (d.vx / speed);
            s.sin = (float) (d.vz / speed);
            s.stretch = 1 + (float) Math.min(1.1, speed * 7);
        }
        for (int i = 0; i < POINTS; i++) // fingers thrown out by the impact
            if (random.nextFloat() < 0.14f) s.edge[i] = 1.35f + random.nextFloat() * 0.55f;
        s.minA = solidTop(level, pos.west(), top) ? pos.getX() - 1 : pos.getX();
        s.maxA = solidTop(level, pos.east(), top) ? pos.getX() + 2 : pos.getX() + 1;
        s.minB = solidTop(level, pos.north(), top) ? pos.getZ() - 1 : pos.getZ();
        s.maxB = solidTop(level, pos.south(), top) ? pos.getZ() + 2 : pos.getZ() + 1;
        if (d.size > 0.016f && speed > 0.04) {
            for (int i = 0; i < 2; i++) { // flecks flung onwards
                double far = s.size * (1.6 + random.nextDouble() * 2.2);
                double fx = x + s.cos * far + jitter(0.05), fz = z + s.sin * far + jitter(0.05);
                if (fx < s.minA || fx > s.maxA || fz < s.minB || fz > s.maxB) continue;
                Stain fleck = stain(pos, fx, s.y, fz, 0.008f + random.nextFloat() * 0.012f);
                fleck.minA = s.minA;
                fleck.maxA = s.maxA;
                fleck.minB = s.minB;
                fleck.maxB = s.maxB;
            }
        }
        absorb(s);
    }

    /** Puddles that touch run together: the bigger one takes the smaller one's liquid and reaches toward it. */
    private static void absorb(Stain into) {
        for (int i = stains.size() - 1; i >= 0; i--) {
            Stain o = stains.get(i);
            if (o == into || o.water || o.face != Direction.UP || Math.abs(o.y - into.y) > 0.02 || o.size > into.size) continue;
            double dx = o.x - into.x, dz = o.z - into.z, far = Math.sqrt(dx * dx + dz * dz);
            if (far > (into.size + o.size) * 0.9) continue;
            into.size = Math.min(0.5f, (float) Math.sqrt(into.size * into.size + o.size * o.size * 0.7f));
            into.x += dx * 0.2;
            into.z += dz * 0.2;
            int at = (int) Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI * 2) * POINTS), (long) POINTS);
            into.edge[at] = Math.min(1.35f, into.edge[at] + 0.1f);
            stains.remove(i);
        }
    }

    private static void wall(ClientLevel level, Drop d, BlockPos pos, Direction face, double x, double y, double z) {
        double lift = 0.003 + random.nextDouble() * 0.005;
        x += face.getStepX() * lift;
        z += face.getStepZ() * lift;
        boolean alongX = face.getAxis() == Direction.Axis.Z;
        for (int i = stains.size() - 1; i >= 0; i--) {
            Stain s = stains.get(i);
            if (s.face != face || !s.block.equals(pos)) continue;
            double a = alongX ? x - s.x : z - s.z, b = y - s.y, reach = s.size * 0.8;
            if (a * a + b * b > reach * reach) continue;
            s.size = Math.min(0.17f, (float) Math.sqrt(s.size * s.size + d.size * d.size * 2.5f));
            s.dripTo = (float) Math.min(y - s.minB - 0.01, s.dripTo + d.size * 3);
            s.age = Math.min(s.age, 200);
            return;
        }
        Stain s = stain(pos, x, y, z, d.size * 2.6f + 0.012f);
        s.face = face;
        for (int i = 0; i < POINTS; i++)
            if (random.nextFloat() < 0.1f) s.edge[i] = 1.3f + random.nextFloat() * 0.4f;
        s.minA = alongX ? pos.getX() : pos.getZ();
        s.maxA = s.minA + 1;
        s.minB = pos.getY();
        s.maxB = pos.getY() + 1;
        // drips may run on down the blocks underneath
        for (int i = 1; i <= 2; i++) {
            BlockPos below = pos.below(i), front = below.relative(face);
            if (!level.getBlockState(below).isCollisionShapeFullBlock(level, below)
                    || !level.getBlockState(front).getCollisionShape(level, front).isEmpty()) break;
            s.minB = below.getY();
        }
        if (d.size > 0.012f) s.dripTo = (float) Math.min(y - s.minB - 0.01, d.size * (10 + random.nextFloat() * 30));
    }

    private static void cloud(BlockPos pos, double x, double y, double z, float size) {
        for (Stain s : stains) {
            if (!s.water) continue;
            double dx = x - s.x, dz = z - s.z;
            if (dx * dx + dz * dz < 0.06) {
                s.size = Math.min(0.5f, s.size + size * 0.4f);
                s.age = Math.min(s.age, 30);
                return;
            }
        }
        Stain s = stain(pos, x, y, z, 0.08f + size * 3);
        s.water = true;
        s.life = 160;
        s.minA = pos.getX() - 1;
        s.maxA = pos.getX() + 2;
        s.minB = pos.getZ() - 1;
        s.maxB = pos.getZ() + 2;
    }

    // ---- drawing ----

    /** Bright red when fresh, turning a deep brown-black over about a minute. */
    private static int color(float age, float shade, float shine, int alpha) {
        float t = Math.min(1.0f, age / 1200.0f);
        float r = (150 - 104 * t) * shade, g = (4 + 8 * t) * shade, b = (8 + 2 * t) * shade;
        float wet = shine * (1 - 0.8f * t);
        r += (255 - r) * wet;
        g += (205 - g) * wet;
        b += (205 - b) * wet;
        return alpha << 24 | (int) Math.min(255, r) << 16 | (int) g << 8 | (int) b;
    }

    private static int light(ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        return level.getBrightness(LightLayer.BLOCK, pos) << 4 | level.getBrightness(LightLayer.SKY, pos) << 20;
    }

    static void render(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, float part) {
        for (int pass = 0; pass < 2; pass++)
            for (Stain s : stains) draw(pose, buffer, level, camera, s, part, pass);
        for (Drop d : drops) {
            float x = (float) (d.px + (d.x - d.px) * part - camera.x);
            float y = (float) (d.py + (d.y - d.py) * part - camera.y);
            float z = (float) (d.pz + (d.z - d.pz) * part - camera.z);
            if (x * x + y * y + z * z < 0.3f) continue;
            int light = light(level, camera.x + x, camera.y + y, camera.z + z);
            Vector3f at = new Vector3f(x, y, z);
            Drop n = d.next;
            if (n != null && !n.gone) {
                Vector3f to = new Vector3f((float) (n.px + (n.x - n.px) * part - camera.x),
                        (float) (n.py + (n.y - n.py) * part - camera.y), (float) (n.pz + (n.z - n.pz) * part - camera.z));
                float apart = to.distance(at);
                if (apart > 0.45f) d.next = null;
                else if (apart > 0.002f) {
                    float thin = 1 - apart / 0.7f; // stretched liquid gets thinner
                    tube(pose, buffer, at, to, d.size * thin, n.size * thin, d.age, light);
                }
            }
            Vector3f way = new Vector3f((float) d.vx, (float) d.vy, (float) d.vz);
            float speed = way.length();
            if (speed < 1.0e-4f) way.set(0, 1, 0); else way.div(speed);
            Vector3f half = new Vector3f(way).mul(d.size * (0.3f + speed * 2.5f));
            bead(pose, buffer, new Vector3f(at).sub(half), new Vector3f(at).add(half), d.size, d.age, light);
        }
    }

    /** A vertex of something round: the colour carries its own highlight. */
    private static void wet(PoseStack.Pose pose, VertexConsumer buffer, Vector3f p, Vector3f n, float age, int light) {
        Vector3f half = new Vector3f(p).negate().normalize().add(SUN).normalize();
        float shine = (float) Math.pow(Math.max(0, n.dot(half)), 18) * 0.85f;
        float shade = 0.72f + 0.45f * Math.max(0, n.dot(SUN));
        vertex(pose, buffer, p.x, p.y, p.z, color(age, shade, shine, 245), light, 0, 1, 0);
    }

    private static Vector3f[] frame(Vector3f along) {
        Vector3f a = new Vector3f(Math.abs(along.y) > 0.9f ? 1 : 0, Math.abs(along.y) > 0.9f ? 0 : 1, 0)
                .cross(along).normalize();
        return new Vector3f[]{a, new Vector3f(along).cross(a)};
    }

    private static Vector3f out(Vector3f[] f, int side, int sides) {
        double angle = Math.PI * 2 * side / sides;
        return new Vector3f(f[0]).mul((float) Math.cos(angle)).add(new Vector3f(f[1]).mul((float) Math.sin(angle)));
    }

    private static void tube(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to,
                             float r0, float r1, float age, int light) {
        Vector3f[] f = frame(new Vector3f(to).sub(from).normalize());
        for (int side = 0; side < 6; side++) {
            Vector3f n0 = out(f, side, 6), n1 = out(f, side + 1, 6);
            wet(pose, buffer, new Vector3f(n0).mul(r0).add(from), n0, age, light);
            wet(pose, buffer, new Vector3f(n1).mul(r0).add(from), n1, age, light);
            wet(pose, buffer, new Vector3f(n1).mul(r1).add(to), n1, age, light);
            wet(pose, buffer, new Vector3f(n0).mul(r1).add(to), n0, age, light);
        }
    }

    private static void bead(PoseStack.Pose pose, VertexConsumer buffer, Vector3f tail, Vector3f nose,
                             float radius, float age, int light) {
        Vector3f way = new Vector3f(nose).sub(tail);
        float length = way.length();
        if (length < 1.0e-5f) way.set(0, 1, 0); else way.div(length);
        Vector3f[] f = frame(way);
        Vector3f mid = new Vector3f(tail).add(nose).mul(0.5f);
        int rings = 5, sides = radius > 0.018f ? 8 : 6;
        for (int ring = 0; ring < rings; ring++) {
            for (int side = 0; side < sides; side++) {
                for (int corner = 0; corner < 4; corner++) {
                    double phi = Math.PI * (ring + (corner >= 2 ? 1 : 0)) / rings;
                    float wide = (float) Math.sin(phi), ahead = (float) -Math.cos(phi);
                    Vector3f n = out(f, side + (corner == 1 || corner == 2 ? 1 : 0), sides).mul(wide)
                            .add(new Vector3f(way).mul(ahead));
                    Vector3f p = new Vector3f(n).mul(radius).add(mid).add(new Vector3f(way).mul(ahead * length / 2));
                    wet(pose, buffer, p, n, age, light);
                }
            }
        }
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera,
                             Stain s, float part, int pass) {
        float age = s.age + part, left = Math.max(0, 1 - age / s.life);
        Direction face = s.face;
        int light = light(level, s.x + face.getStepX() * 0.1, s.y + face.getStepY() * 0.1, s.z + face.getStepZ() * 0.1);
        float grown = s.size * Math.min(1.0f, 0.55f + age / 14.0f);
        float[] a = new float[POINTS], b = new float[POINTS];
        for (int i = 0; i < POINTS; i++) {
            double angle = Math.PI * 2 * i / POINTS;
            float ca = (float) Math.cos(angle), sa = (float) Math.sin(angle);
            // smooth the outline a little so it reads as liquid, keeping the thrown fingers
            float r = grown * (s.edge[i] * 0.7f + (s.edge[(i + 1) % POINTS] + s.edge[(i + POINTS - 1) % POINTS]) * 0.15f);
            // a big puddle creeps out unevenly, in lobes, never as a neat circle
            float lumpy = Math.min(1, Math.max(0, (grown - 0.06f) * 8));
            r *= 1 + lumpy * (float) (0.24 * Math.sin(2 * angle + s.phase) + 0.17 * Math.sin(3 * angle + s.phase * 2.7)
                    + 0.09 * Math.sin(5 * angle + s.phase * 4.1));
            float along = ca * r * s.stretch / (float) Math.sqrt(s.stretch), across = sa * r / (float) Math.sqrt(s.stretch);
            a[i] = along * s.cos - across * s.sin;
            b[i] = along * s.sin + across * s.cos;
        }
        int alpha = s.water ? (int) (140 * left) : (int) (255 * Math.min(1.0f, left * 4));
        int fill = color(age, 0.95f, 0, alpha), rim = color(age, 0.66f, 0, alpha);
        boolean under = pass == 0;
        float lift = under ? 0.003f : 0.006f;
        float wide = under ? 1 : 1 - Math.min(0.16f, 0.012f / Math.max(0.01f, grown));
        int body = s.water ? color(age, 1, 0, under ? alpha / 2 : alpha) : under ? rim : fill;
        for (int i = 0; i < POINTS; i++) {
            int j = (i + 1) % POINTS;
            flat(pose, buffer, camera, s, 0, 0, body, light, lift);
            flat(pose, buffer, camera, s, 0, 0, body, light, lift);
            flat(pose, buffer, camera, s, a[j] * wide, b[j] * wide, body, light, lift);
            flat(pose, buffer, camera, s, a[i] * wide, b[i] * wide, body, light, lift);
        }
        if (under) return;
        int mid = fill, core = fill;
        if (s.drip > 0.004f) {
            float w = Math.min(0.022f, s.size * 0.28f);
            flat(pose, buffer, camera, s, -w, 0, mid, light, 0.007f);
            flat(pose, buffer, camera, s, w, 0, mid, light, 0.007f);
            flat(pose, buffer, camera, s, w * 0.65f, -s.drip, mid, light, 0.007f);
            flat(pose, buffer, camera, s, -w * 0.65f, -s.drip, mid, light, 0.007f);
            spot(pose, buffer, camera, s, 0, -s.drip, w * 1.15f, core, light, 0.0075f); // bead at the tip
            spot(pose, buffer, camera, s, -w * 0.3f, -s.drip + w * 0.3f, w * 0.35f, color(age, 1, 0.6f, alpha), light, 0.0085f);
        }
        // the wet glint, which fades as it dries
        float wet = Math.max(0, 1 - age / 700.0f);
        if (!s.water && s.size > 0.15f && wet > 0) {
            int glint = color(age, 1, 0.55f, (int) (85 * wet));
            spot(pose, buffer, camera, s, -grown * 0.3f, face == Direction.UP ? -grown * 0.3f : grown * 0.3f,
                    Math.min(0.03f, grown * 0.12f), glint, light, 0.008f);
        }
    }

    private static void spot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Stain s, float a, float b,
                             float r, int color, int light, float lift) {
        for (int i = 0; i < 8; i++) {
            double a0 = Math.PI * 2 * i / 8, a1 = Math.PI * 2 * (i + 1) / 8;
            flat(pose, buffer, camera, s, a, b, color, light, lift);
            flat(pose, buffer, camera, s, a, b, color, light, lift);
            flat(pose, buffer, camera, s, a + r * (float) Math.cos(a1), b + r * (float) Math.sin(a1), color, light, lift);
            flat(pose, buffer, camera, s, a + r * (float) Math.cos(a0), b + r * (float) Math.sin(a0), color, light, lift);
        }
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Stain s, float a, float b,
                             int color, int light) {
        flat(pose, buffer, camera, s, a, b, color, light, 0);
    }

    /** A point on the stain's surface: a runs sideways; b runs along z on floors and upward on walls. */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Stain s, float a, float b,
                             int color, int light, float lift) {
        boolean floor = s.face == Direction.UP, alongX = s.face.getAxis() != Direction.Axis.X;
        double x = s.x + s.face.getStepX() * lift, y = s.y + s.face.getStepY() * lift, z = s.z + s.face.getStepZ() * lift;
        if (alongX) x = Math.clamp(x + a, s.minA, s.maxA);
        else z = Math.clamp(z + a, s.minA, s.maxA);
        if (floor) z = Math.clamp(z + b, s.minB, s.maxB);
        else y = Math.clamp(y + b, s.minB, s.maxB);
        vertex(pose, buffer, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z), color, light,
                0, 1, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int color,
                               int light, float nx, float ny, float nz) {
        Vector3f p = pose.pose().transformPosition(x, y, z, new Vector3f());
        Vector3f n = pose.transformNormal(nx, ny, nz, new Vector3f());
        buffer.addVertex(p.x, p.y, p.z, color, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
