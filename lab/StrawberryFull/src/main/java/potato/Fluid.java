package potato;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Liquid drops with their own physics, drawn as smooth 3D shapes: rain, splashes, storm spray and blood.
 * Positions are blended between game ticks every frame, so movement stays smooth.
 */
public class Fluid implements ClientModInitializer {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("strawberry_mod", "textures/white.png");
    private static final int MAX_DROPS = 3200, MAX_MARKS = 900;
    static final int RAIN = 0, SPLASH = 1, BLOOD = 2, SPRAY = 3;

    private static final class Drop {
        int kind, age;
        double x, y, z, px, py, pz, vx, vy, vz;
        float size;
    }

    /** Something lying flat: a ripple on water, a wet spot, or a blood stain. */
    private static final class Mark {
        int kind, age, life;
        double x, y, z;
        float size, turn;
    }

    private static final List<Drop> drops = new ArrayList<>();
    private static final List<Mark> marks = new ArrayList<>();
    private static final RandomSource random = RandomSource.create();
    private static Object world;
    private static int falling; // rain drops and their small splashes

    public static int count(int kind) {
        int n = 0;
        for (Drop d : drops) if (d.kind == kind) n++;
        if (kind == BLOOD) for (Mark m : marks) if (m.kind == BLOOD) n++;
        return n;
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Blood.Spray.TYPE, (spray, context) -> context.client().execute(() -> {
            for (int i = 0; i < spray.amount() * 3; i++)
                add(BLOOD, spray.x() + jitter(0.12), spray.y() + jitter(0.12), spray.z() + jitter(0.12),
                        jitter(0.11), random.nextDouble() * 0.2 + 0.02, jitter(0.11), 0.008f + random.nextFloat() * random.nextFloat() * 0.022f);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(Fluid::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Fluid::render);
    }

    private static double jitter(double amount) {
        return (random.nextDouble() - 0.5) * 2 * amount;
    }

    private static void add(int kind, double x, double y, double z, double vx, double vy, double vz, float size) {
        if (drops.size() >= MAX_DROPS && kind != BLOOD) return;
        Drop d = new Drop();
        d.kind = kind;
        d.x = d.px = x;
        d.y = d.py = y;
        d.z = d.pz = z;
        d.vx = vx;
        d.vy = vy;
        d.vz = vz;
        d.size = size;
        drops.add(d);
    }

    private static void mark(int kind, double x, double y, double z, float size, int life) {
        if (marks.size() >= MAX_MARKS) marks.remove(0);
        Mark m = new Mark();
        m.kind = kind;
        m.x = x;
        m.y = y;
        m.z = z;
        m.size = size;
        m.life = life;
        m.turn = random.nextFloat() * 6.28f;
        marks.add(m);
    }

    private static void tick(Minecraft client) {
        ClientLevel level = client.level;
        if (level != world) {
            drops.clear();
            marks.clear();
            world = level;
        }
        if (level == null || client.player == null || client.isPaused()) return;

        falling = count(RAIN) + count(SPLASH);
        float rain = level.getRainLevel(1.0f);
        if (rain > 0.05f) rainfall(level, client.player.position(), (int) (rain * (level.isThundering() ? 70 : 40)));
        if (level.isThundering()) waves(level, client.player.position());

        for (int i = drops.size() - 1; i >= 0; i--) {
            if (step(level, drops.get(i))) {
                drops.set(i, drops.get(drops.size() - 1));
                drops.remove(drops.size() - 1);
            }
        }
        marks.removeIf(m -> ++m.age > m.life);
    }

    private static void rainfall(ClientLevel level, Vec3 at, int count) {
        for (int i = 0; i < count && falling + i < 1900; i++) {
            double x = at.x + jitter(14), z = at.z + jitter(14);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            double y = Math.max(at.y + 9, top + 3) + random.nextDouble() * 4;
            if (!level.isRainingAt(BlockPos.containing(x, Math.max(top, y), z))) continue; // deserts stay dry
            add(RAIN, x, y, z, 0.02, -0.75 - random.nextDouble() * 0.15, 0.01, 0.021f);
        }
    }

    private record Edge(int x, double y, int z, Direction side) {}
    private static final List<Edge> edges = new ArrayList<>();
    private static int edgeAge;

    private static void findEdges(ClientLevel level, Vec3 at) {
        edges.clear();
        int cx = (int) Math.floor(at.x), cz = (int) Math.floor(at.z);
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 18; z <= cz + 18; z++) {
                BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
                FluidState water = level.getFluidState(pos);
                if (!water.is(FluidTags.WATER)) continue;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos next = pos.relative(side);
                    BlockState wall = level.getBlockState(next);
                    if (wall.getFluidState().isEmpty() && !wall.getCollisionShape(level, next).isEmpty())
                        edges.add(new Edge(x, pos.getY() + water.getHeight(level, pos), z, side));
                }
            }
        }
    }

    /** Storm swell: a wave sweeps along the shore and breaks against every block it meets. */
    private static void waves(ClientLevel level, Vec3 at) {
        if (edgeAge-- <= 0) {
            findEdges(level, at);
            edgeAge = 20;
        }
        double time = level.getGameTime() * 0.16;
        for (Edge e : edges) {
            double surge = Math.sin(time - (e.x + e.z) * 0.45);
            if (surge < 0.55 || random.nextDouble() > 0.45) continue;
            double power = (surge - 0.55) / 0.45;
            int sx = e.side.getStepX(), sz = e.side.getStepZ();
            for (int n = 0; n < 2 + (int) (power * 7); n++) {
                double along = jitter(0.5);
                add(SPRAY, e.x + 0.5 + sx * 0.46 + (sz != 0 ? along : 0), e.y + 0.05,
                        e.z + 0.5 + sz * 0.46 + (sx != 0 ? along : 0),
                        sx * (random.nextDouble() * 0.09 - 0.05) + jitter(0.025),
                        0.16 + random.nextDouble() * 0.26 + power * 0.14,
                        sz * (random.nextDouble() * 0.09 - 0.05) + jitter(0.025),
                        0.03f + random.nextFloat() * 0.035f);
            }
            if (random.nextDouble() < 0.12)
                mark(SPLASH, e.x + 0.5 + sx * 0.3, e.y + 0.012, e.z + 0.5 + sz * 0.3, 0.45f, 16);
        }
    }

    /** Moves one drop by one tick. True means it is finished. */
    private static boolean step(ClientLevel level, Drop d) {
        d.px = d.x;
        d.py = d.y;
        d.pz = d.z;
        d.vy -= d.kind == RAIN ? 0.02 : 0.045;
        if (d.kind == RAIN) d.vy = Math.max(d.vy, -0.95);
        double nx = d.x + d.vx, ny = d.y + d.vy, nz = d.z + d.vz;
        if (++d.age > 200) return true;

        // check along the path so fast drops do not slip through thin blocks
        for (int part = 1; part <= 4; part++) {
            double t = part / 4.0;
            double x = d.x + (nx - d.x) * t, y = d.y + (ny - d.y) * t, z = d.z + (nz - d.z) * t;
            BlockPos pos = BlockPos.containing(x, y, z);
            FluidState fluid = level.getFluidState(pos);
            if (!fluid.isEmpty() && d.vy < 0) {
                double surface = pos.getY() + fluid.getHeight(level, pos);
                if (y <= surface) {
                    if (d.kind == RAIN) mark(SPLASH, x, surface + 0.01, z, 0.22f, 14);
                    splash(d, x, surface, z);
                    return true;
                }
            }
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = pos.getY() + shape.max(Direction.Axis.Y);
            double localX = x - pos.getX(), localZ = z - pos.getZ();
            boolean inside = y < top && y >= pos.getY() + shape.min(Direction.Axis.Y)
                    && localX >= shape.min(Direction.Axis.X) && localX <= shape.max(Direction.Axis.X)
                    && localZ >= shape.min(Direction.Axis.Z) && localZ <= shape.max(Direction.Axis.Z);
            if (!inside) continue;
            if (d.py >= top - 0.05) { // landed on top
                if (d.kind == BLOOD) mark(BLOOD, x, top + 0.004 + random.nextFloat() * 0.004, z, d.size * 3.6f + 0.02f, 2400);
                else if (d.kind == RAIN) mark(RAIN, x, top + 0.006, z, 0.09f, 18);
                splash(d, x, top, z);
            }
            return true;
        }
        d.x = nx;
        d.y = ny;
        d.z = nz;
        return false;
    }

    private static void splash(Drop d, double x, double y, double z) {
        if (d.kind != RAIN || falling > 1900) return; // only rain breaks into smaller drops
        falling += 3;
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2, speed = 0.03 + random.nextDouble() * 0.07;
            add(SPLASH, x, y + 0.03, z, Math.cos(angle) * speed, 0.09 + random.nextDouble() * 0.13,
                    Math.sin(angle) * speed, 0.012f + random.nextFloat() * 0.012f);
        }
    }

    // ---- drawing ----

    private static void render(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null || (drops.isEmpty() && marks.isEmpty())) return;
        float part = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityTranslucent(WHITE),
                (pose, buffer) -> {
                    for (Mark m : marks) drawMark(pose, buffer, level, camera, m, part);
                    for (Drop d : drops) drawDrop(pose, buffer, level, camera, d, part);
                });
    }

    private static int light(ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y + 0.05, z);
        return level.getBrightness(LightLayer.BLOCK, pos) << 4 | level.getBrightness(LightLayer.SKY, pos) << 20;
    }

    /** Bright red when fresh, turning nearly black-brown over about a minute. */
    private static int bloodColor(int age, int alpha) {
        float t = Math.min(1.0f, age / 1200.0f);
        int r = (int) (170 - 122 * t), g = (int) (6 + 6 * t), b = (int) (8 + 2 * t);
        return alpha << 24 | r << 16 | g << 8 | b;
    }

    private static void drawDrop(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera,
                                 Drop d, float part) {
        double x = d.px + (d.x - d.px) * part, y = d.py + (d.y - d.py) * part, z = d.pz + (d.z - d.pz) * part;
        if (camera.distanceToSqr(x, y, z) < 0.35) return;
        int color = d.kind == BLOOD ? bloodColor(d.age, 240) : d.kind == RAIN ? 0xB8D8E8FF : 0xD8EAF5FF;
        // stretch the drop along the way it is moving
        Vector3f up = new Vector3f((float) d.vx, (float) d.vy, (float) d.vz);
        float speed = up.length();
        if (speed < 1.0e-4f) up.set(0, 1, 0); else up.div(speed);
        float length = d.size * (1.0f + speed * (d.kind == RAIN ? 16.0f : d.kind == BLOOD ? 7.0f : 4.0f));
        Vector3f a = new Vector3f(Math.abs(up.y) > 0.9f ? 1 : 0, Math.abs(up.y) > 0.9f ? 0 : 1, 0).cross(up).normalize();
        Vector3f b = new Vector3f(up).cross(a);
        int sides = d.size > 0.02f ? 8 : 6, rings = 5;
        int light = light(level, x, y, z);
        float cx = (float) (x - camera.x), cy = (float) (y - camera.y), cz = (float) (z - camera.z);
        for (int ring = 0; ring < rings; ring++) {
            for (int side = 0; side < sides; side++) {
                for (int corner = 0; corner < 4; corner++) {
                    int r = ring + (corner >= 2 ? 1 : 0);
                    int s = side + (corner == 1 || corner == 2 ? 1 : 0);
                    double phi = Math.PI * r / rings, theta = Math.PI * 2 * s / sides;
                    float round = (float) Math.sin(phi), tip = (float) Math.cos(phi);
                    // r = 0 is the thin tail behind, r = rings the round nose in front
                    float width = d.size * round * (tip > 0 ? 1 - 0.45f * tip : 1);
                    float height = tip > 0 ? -length * tip : -d.size * tip;
                    Vector3f n = new Vector3f(a).mul(round * (float) Math.cos(theta))
                            .add(new Vector3f(b).mul(round * (float) Math.sin(theta)))
                            .add(new Vector3f(up).mul(-tip));
                    Vector3f p = new Vector3f(a).mul(width * (float) Math.cos(theta))
                            .add(new Vector3f(b).mul(width * (float) Math.sin(theta)))
                            .add(new Vector3f(up).mul(height)).add(cx, cy, cz);
                    vertex(pose, buffer, p.x, p.y, p.z, color, light, n.x, n.y, n.z);
                }
            }
        }
    }

    private static void drawMark(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera,
                                 Mark m, float part) {
        float age = m.age + part, left = Math.max(0, 1 - age / m.life);
        float x = (float) (m.x - camera.x), y = (float) (m.y - camera.y), z = (float) (m.z - camera.z);
        int light = light(level, m.x, m.y, m.z);
        int sides = 14;
        for (int i = 0; i < sides; i++) {
            float a0 = m.turn + 6.2832f * i / sides, a1 = m.turn + 6.2832f * (i + 1) / sides;
            float r0, r1, inner, size;
            int color;
            if (m.kind == BLOOD) {
                size = m.size * Math.min(1.0f, 0.4f + age / 12.0f); // spreads as it settles
                r0 = size * (0.9f + 0.14f * (float) Math.sin(i * 1.3f + m.turn * 5));
                r1 = size * (0.9f + 0.14f * (float) Math.sin((i + 1) % sides * 1.3f + m.turn * 5));
                inner = 0;
                color = bloodColor(m.age, (int) (235 * Math.min(1.0f, left * 4)));
            } else if (m.kind == SPLASH) { // a ring widening over water
                size = m.size * (0.2f + age / m.life);
                r0 = r1 = size;
                inner = 0.75f;
                color = (int) (170 * left) << 24 | 0xDCEBFF;
            } else {
                r0 = r1 = m.size * (0.5f + 0.5f * age / m.life);
                inner = 0;
                color = (int) (110 * left) << 24 | 0xC4DCFF;
            }
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            vertex(pose, buffer, x + c0 * r0 * inner, y, z + s0 * r0 * inner, color, light, 0, 1, 0);
            vertex(pose, buffer, x + c1 * r1 * inner, y, z + s1 * r1 * inner, color, light, 0, 1, 0);
            vertex(pose, buffer, x + c1 * r1, y, z + s1 * r1, color, light, 0, 1, 0);
            vertex(pose, buffer, x + c0 * r0, y, z + s0 * r0, color, light, 0, 1, 0);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int color,
                               int light, float nx, float ny, float nz) {
        Vector3f p = pose.pose().transformPosition(x, y, z, new Vector3f());
        Vector3f n = pose.transformNormal(nx, ny, nz, new Vector3f());
        buffer.addVertex(p.x, p.y, p.z, color, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
