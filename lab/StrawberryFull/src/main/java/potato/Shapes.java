package potato;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Reshapes full blocks as the chunk is built. Loose ground melts into slopes (neighbouring blocks share
 * corners, so there are no gaps), outer edges are rounded by an amount that depends on the material, and
 * rock stays sharp or nearly so. Only the look changes; you still collide with cubes.
 */
public class Shapes implements ClientModInitializer {
    private record Material2(boolean soft, float radius) {}

    private static final Map<BlockState, Material2> MATERIALS = new ConcurrentHashMap<>();

    @Override
    public void onInitializeClient() {
        if (FabricLoader.getInstance().getConfigDir().resolve("strawberry_shapes_off.txt").toFile().exists()) return;
        ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register((model, context) -> {
            BlockState state = context.state();
            return state.isAir() || !state.getFluidState().isEmpty() ? model : new Smooth(model);
        }));
    }

    private static Material2 material(BlockState state) {
        return MATERIALS.computeIfAbsent(state, s -> {
            String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if (n.endsWith("dirt") || n.equals("grass_block") || n.equals("podzol") || n.equals("mycelium")
                    || n.equals("sand") || n.equals("red_sand") || n.equals("gravel") || n.equals("clay")
                    || n.equals("mud") || n.equals("snow_block") || n.equals("moss_block") || n.startsWith("soul_s")
                    || n.endsWith("concrete_powder")) return new Material2(true, 0.22f);
            if (n.contains("obsidian") || n.equals("bedrock")) return new Material2(false, 0);
            if (n.endsWith("_log") || n.endsWith("_wood") || n.endsWith("_stem")) return new Material2(false, 0.32f);
            if (n.contains("stone") || n.contains("ore") || n.contains("slate") || n.contains("granite")
                    || n.contains("diorite") || n.contains("andesite") || n.contains("basalt") || n.contains("tuff")
                    || n.contains("brick")) return new Material2(false, 0.07f);
            return new Material2(false, 0.1f);
        });
    }

    private static boolean solid(BlockState s) {
        return s.isSolidRender();
    }

    /** Rock only sometimes gets a worn edge, chosen by position so it never flickers. */
    private static float radius(BlockState s, BlockPos p) {
        Material2 m = material(s);
        if (m.radius() == 0.07f && ((p.getX() * 73 ^ p.getY() * 179 ^ p.getZ() * 283) & 3) < 2) return 0;
        return m.radius();
    }

    /** Where a shared block corner moves to. It depends only on the eight cells around it. */
    private static float[] corner(BlockAndTintGetter world, int x, int y, int z) {
        boolean[] full = new boolean[8];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int count = 0;
        for (int i = 0; i < 8; i++) {
            BlockState s = world.getBlockState(at.set(x - 1 + (i & 1), y - 1 + (i >> 1 & 1), z - 1 + (i >> 2 & 1)));
            full[i] = solid(s);
            if (full[i]) {
                if (!material(s).soft()) return new float[3]; // hard blocks hold their shape
                count++;
            } else if (!s.getFluidState().isEmpty() || (!s.isAir() && !s.canBeReplaced())) {
                return new float[3];
            }
        }
        float[] sum = new float[3];
        if (count == 0 || count == 8) return sum;
        int crossings = 0;
        for (int i = 0; i < 8; i++) {
            for (int axis = 0; axis < 3; axis++) {
                int j = i | 1 << axis;
                if (j == i || full[i] == full[j]) continue;
                for (int k = 0; k < 3; k++) sum[k] += k == axis ? 0 : ((i >> k & 1) - 0.5f);
                crossings++;
            }
        }
        for (int k = 0; k < 3; k++) sum[k] = sum[k] / crossings * 0.9f;
        return sum;
    }

    private static final class Smooth implements BlockStateModel {
        private final BlockStateModel base;

        Smooth(BlockStateModel base) {
            this.base = base;
        }

        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
            base.collectParts(random, parts);
        }

        @Override
        public Material.Baked particleMaterial() {
            return base.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return base.materialFlags();
        }

        @Override
        public void emitQuads(QuadEmitter out, BlockAndTintGetter world, BlockPos pos, BlockState state,
                              RandomSource random, Predicate<Direction> cull) {
            if (!solid(state)) {
                base.emitQuads(out, world, pos, state, random, cull);
                return;
            }
            List<BlockStateModelPart> parts = new ArrayList<>();
            base.collectParts(random, parts);
            Face[] faces = new Face[6];
            for (BlockStateModelPart part : parts) {
                for (int d = 0; d <= 6; d++) {
                    Direction side = d == 6 ? null : Direction.values()[d];
                    if (side != null && cull.test(side)) continue;
                    for (BakedQuad quad : part.getQuads(side)) {
                        if (side == null) {
                            out.fromBakedQuad(quad);
                            out.emit();
                            continue;
                        }
                        if (faces[d] == null) faces[d] = new Face(world, pos, state, side);
                        faces[d].emit(out, quad);
                    }
                }
            }
        }
    }

    /** One visible side of a block: works out how to bend it, then cuts each texture layer to fit. */
    private static final class Face {
        private final Direction side;
        private final int n, a, b;                        // normal axis and the two axes along the face
        private final float depthAt;                      // 0 or 1 on the normal axis
        private final float radius;
        private final float[][] corners = new float[4][];
        private final boolean[] round = new boolean[4];   // edges at a=0, a=1, b=0, b=1
        private final float[][] ends = new float[4][2];

        Face(BlockAndTintGetter world, BlockPos pos, BlockState state, Direction side) {
            this.side = side;
            n = side.getAxis().ordinal();
            a = n == 0 ? 1 : 0;
            b = n == 2 ? 1 : 2;
            depthAt = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            radius = radius(state, pos);
            for (int i = 0; i < 4; i++) {
                int[] c = {pos.getX(), pos.getY(), pos.getZ()};
                c[n] += (int) depthAt;
                c[a] += i & 1;
                c[b] += i >> 1;
                corners[i] = corner(world, c[0], c[1], c[2]);
            }
            if (radius <= 0) return;
            for (int e = 0; e < 4; e++) {
                int axis = e < 2 ? a : b, along = e < 2 ? b : a;
                Direction toward = direction(axis, (e & 1) == 1);
                if (!edge(world, pos, toward)) continue;
                round[e] = true;
                for (int end = 0; end < 2; end++) {
                    BlockPos next = pos.relative(direction(along, end == 1));
                    BlockState other = world.getBlockState(next);
                    // taper to sharp where the edge carries on into a block that is not rounded the same way
                    ends[e][end] = !solid(other) || (edge(world, next, toward) && radius(other, next) == radius) ? 1 : 0;
                }
            }
        }

        private boolean edge(BlockAndTintGetter world, BlockPos p, Direction toward) {
            BlockState beside = world.getBlockState(p.relative(toward));
            BlockState diagonal = world.getBlockState(p.relative(toward).relative(side));
            BlockState front = world.getBlockState(p.relative(side));
            return !solid(beside) && !solid(diagonal) && !solid(front) && beside.getFluidState().isEmpty()
                    && front.getFluidState().isEmpty();
        }

        private static Direction direction(int axis, boolean positive) {
            return Direction.fromAxisAndDirection(Direction.Axis.VALUES[axis],
                    positive ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        }

        void emit(QuadEmitter out, BakedQuad quad) {
            out.fromBakedQuad(quad);
            float[][] at = new float[4][3];
            float[][] uv = new float[4][2];
            int origin = -1, alongA = -1, alongB = -1;
            for (int i = 0; i < 4; i++) {
                at[i][0] = out.x(i);
                at[i][1] = out.y(i);
                at[i][2] = out.z(i);
                uv[i][0] = out.u(i);
                uv[i][1] = out.v(i);
                boolean whole = Math.abs(at[i][n] - depthAt) < 0.01f
                        && (near(at[i][a], 0) || near(at[i][a], 1)) && (near(at[i][b], 0) || near(at[i][b], 1));
                if (!whole) {
                    out.emit(); // not a plain full face, leave it as it was
                    return;
                }
                int key = Math.round(at[i][a]) + 2 * Math.round(at[i][b]);
                if (key == 0) origin = i;
                if (key == 1) alongA = i;
                if (key == 2) alongB = i;
            }
            if (origin < 0 || alongA < 0 || alongB < 0) {
                out.emit();
                return;
            }
            out.clear();

            TreeSet<Float> lines = new TreeSet<>(List.of(0.0f, 1.0f));
            if (round[0] || round[1] || round[2] || round[3])
                for (float l : new float[]{radius * 0.4f, radius, 1 - radius, 1 - radius * 0.4f}) lines.add(l);
            Float[] cuts = lines.toArray(Float[]::new);
            // keep the winding of the original quad
            boolean flip = !positiveWinding(at);
            for (int i = 0; i + 1 < cuts.length; i++) {
                for (int j = 0; j + 1 < cuts.length; j++) {
                    out.fromBakedQuad(quad);
                    float[][] q = {{cuts[i], cuts[j]}, {cuts[i + 1], cuts[j]}, {cuts[i + 1], cuts[j + 1]}, {cuts[i], cuts[j + 1]}};
                    boolean ccw = aCrossBIsNormal();
                    if (flip) ccw = !ccw;
                    for (int v = 0; v < 4; v++) {
                        float[] st = q[ccw ? v : (4 - v) % 4];
                        vertex(out, v, st[0], st[1]);
                        float u0 = uv[origin][0] + (uv[alongA][0] - uv[origin][0]) * st[0] + (uv[alongB][0] - uv[origin][0]) * st[1];
                        float v0 = uv[origin][1] + (uv[alongA][1] - uv[origin][1]) * st[0] + (uv[alongB][1] - uv[origin][1]) * st[1];
                        out.uv(v, u0, v0);
                    }
                    out.cullFace(side);
                    out.emit();
                }
            }
        }

        private static boolean near(float value, float target) {
            return Math.abs(value - target) < 0.01f;
        }

        private boolean aCrossBIsNormal() {
            boolean rightHanded = n != 1; // x cross z points down
            return rightHanded == (depthAt == 1);
        }

        private boolean positiveWinding(float[][] p) {
            float ux = p[1][0] - p[0][0], uy = p[1][1] - p[0][1], uz = p[1][2] - p[0][2];
            float vx = p[2][0] - p[0][0], vy = p[2][1] - p[0][1], vz = p[2][2] - p[0][2];
            float cross = n == 0 ? uy * vz - uz * vy : n == 1 ? uz * vx - ux * vz : ux * vy - uy * vx;
            return (cross > 0) == (depthAt == 1);
        }

        private void vertex(QuadEmitter out, int v, float s, float t) {
            float[] p = new float[3], normal = new float[3];
            p[n] = depthAt;
            p[a] = s;
            p[b] = t;
            float out1 = depthAt == 1 ? 1 : -1;
            normal[n] = out1;
            float sink = 0;
            for (int e = 0; e < 4; e++) {
                if (!round[e]) continue;
                float across = e < 2 ? s : t, along = e < 2 ? t : s;
                float from = (e & 1) == 0 ? across : 1 - across;
                if (from >= radius - 1.0e-4f) continue;
                float weight = along < radius ? ends[e][0] + (1 - ends[e][0]) * along / radius
                        : along > 1 - radius ? ends[e][1] + (1 - ends[e][1]) * (1 - along) / radius : 1;
                double turn = Math.PI / 4 * (1 - from / radius);
                float moved = (float) (radius * (1 - Math.sin(turn))) - from;
                int axis = e < 2 ? a : b;
                p[axis] += ((e & 1) == 0 ? moved : -moved) * weight;
                sink = Math.max(sink, (float) (radius * (1 - Math.cos(turn))) * weight);
                normal[axis] += ((e & 1) == 0 ? -1 : 1) * (float) Math.tan(turn) * weight;
            }
            p[n] -= out1 * sink;
            for (int k = 0; k < 3; k++) {
                float low = corners[0][k] + (corners[1][k] - corners[0][k]) * s;
                float high = corners[2][k] + (corners[3][k] - corners[2][k]) * s;
                p[k] += low + (high - low) * t;
            }
            // tilt the light on slopes: how far the corners lean along the normal
            float leanA = (corners[1][n] - corners[0][n]) * (1 - t) + (corners[3][n] - corners[2][n]) * t;
            float leanB = (corners[2][n] - corners[0][n]) * (1 - s) + (corners[3][n] - corners[1][n]) * s;
            normal[a] -= leanA * out1;
            normal[b] -= leanB * out1;
            out.pos(v, p[0], p[1], p[2]);
            float shade = shade(normal) / shade(side);
            int grey = Math.max(0, Math.min(255, (int) (255 * Math.min(1.25f, shade))));
            out.color(v, 0xFF000000 | grey << 16 | grey << 8 | grey);
        }

        private static float shade(float[] v) {
            float x = v[0] * v[0], y = v[1] * v[1], z = v[2] * v[2];
            return (x * 0.6f + y * (v[1] > 0 ? 1.0f : 0.5f) + z * 0.8f) / (x + y + z);
        }

        private static float shade(Direction d) {
            return d == Direction.UP ? 1.0f : d == Direction.DOWN ? 0.5f : d.getAxis() == Direction.Axis.Z ? 0.8f : 0.6f;
        }
    }
}
