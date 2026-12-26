package potato;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Trunk cracks and the one-piece falling tree, both drawn with block display entities. */
public class TreeFx implements ModInitializer {
    private static final int STEPS = 14, TICKS_PER_STEP = 3;
    private static final List<Fall> falls = new ArrayList<>();
    private static final Map<String, Long> cracks = new HashMap<>();
    private static int nextId;

    private record Part(BlockPos from, BlockState state, boolean log) {}

    private static final class Fall {
        ServerLevel level;
        String tag;
        List<Part> parts = new ArrayList<>();
        Set<UUID> carried = new HashSet<>();
        double px, py, pz;   // hinge point
        int fx, fz;          // fall direction
        int ticks;
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            falls.clear();
            cracks.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            falls.removeIf(TreeFx::tick);
            // forget cracks on trees that were left alone for a minute
            cracks.entrySet().removeIf(e -> {
                if (server.overworld().getGameTime() - e.getValue() < 1200) return false;
                for (ServerLevel l : server.getAllLevels()) run(l, "kill @e[type=block_display,tag=" + e.getKey() + "]");
                return true;
            });
        });
    }

    private static String crackTag(BlockPos pos) {
        return "crack_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
    }

    /** Jagged dark splits on all four sides of the trunk, deeper and longer with every chop. */
    static void crack(ServerLevel level, BlockPos pos, int hit) {
        String tag = crackTag(pos);
        cracks.put(tag, level.getServer().overworld().getGameTime());
        Random r = new Random(pos.asLong() * 31 + hit);
        for (int side = 0; side < 4; side++) {
            double along = 0.3 + r.nextDouble() * 0.4;
            double y = 0.05 + r.nextDouble() * 0.2;
            for (int i = 0; i < 2 + hit; i++) {
                double wide = 0.025 + 0.015 * hit, tall = 0.14;
                double x, z, sx, sz;
                if (side < 2) {
                    x = pos.getX() + along; z = pos.getZ() + (side == 0 ? -0.012 : 0.992); sx = wide; sz = 0.02;
                } else {
                    z = pos.getZ() + along; x = pos.getX() + (side == 2 ? -0.012 : 0.992); sz = wide; sx = 0.02;
                }
                display(level, x, pos.getY() + y, z, "minecraft:coal_block", tag, new double[] {0, 0, 0}, new double[] {0, 0, 0, 1},
                        new double[] {sx, tall, sz});
                along = Math.max(0.05, Math.min(0.9, along + (r.nextDouble() - 0.5) * 0.18));
                y += tall * 0.85;
                if (y > 0.85) break;
            }
        }
    }

    static void fell(ServerLevel level, ServerPlayer player, BlockPos base, List<BlockPos> logs) {
        Fall f = new Fall();
        f.level = level;
        f.tag = "tree_" + (nextId++) + "_" + level.getGameTime();
        double dx = base.getX() + 0.5 - player.getX(), dz = base.getZ() + 0.5 - player.getZ();
        if (Math.abs(dx) > Math.abs(dz)) f.fx = dx > 0 ? 1 : -1; else f.fz = dz > 0 ? 1 : -1;
        f.px = base.getX() + 0.5 + f.fx * 0.5;
        f.py = base.getY();
        f.pz = base.getZ() + 0.5 + f.fz * 0.5;

        Set<BlockPos> leaves = new LinkedHashSet<>();
        for (BlockPos log : logs) {
            run(level, "kill @e[type=block_display,tag=" + crackTag(log) + "]");
            cracks.remove(crackTag(log));
            f.parts.add(new Part(log, level.getBlockState(log), true));
            for (BlockPos p : BlockPos.betweenClosed(log.offset(-2, -1, -2), log.offset(2, 2, 2))) {
                BlockState s = level.getBlockState(p);
                if (leaves.size() < 160 && s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT)
                        && !s.getValue(LeavesBlock.PERSISTENT)) leaves.add(p.immutable());
            }
        }
        for (BlockPos leaf : leaves) f.parts.add(new Part(leaf, level.getBlockState(leaf), false));

        for (int i = 0; i < f.parts.size(); i++) {
            Part p = f.parts.get(i);
            level.setBlock(p.from, Blocks.AIR.defaultBlockState(), 2);
            display(level, f.px, f.py, f.pz, BuiltInRegistries.BLOCK.getKey(p.state.getBlock()).toString(),
                    f.tag + "_" + i + "\",\"" + f.tag,
                    new double[] {p.from.getX() - f.px, p.from.getY() - f.py, p.from.getZ() - f.pz},
                    new double[] {0, 0, 0, 1}, new double[] {1, 1, 1});
        }
        falls.add(f);
    }

    /** Rotates d about the hinge axis (fz, 0, -fx) by angle. */
    private static double[] turn(Fall f, double x, double y, double z, double angle) {
        double ax = f.fz, az = -f.fx, c = Math.cos(angle), s = Math.sin(angle);
        double dot = (ax * x + az * z) * (1 - c);
        return new double[] {
            x * c + (-az * y) * s + ax * dot,
            y * c + (az * x - ax * z) * s,
            z * c + (ax * y) * s + az * dot };
    }

    private static boolean tick(Fall f) {
        f.ticks++;
        if (f.ticks < 3 || f.ticks % TICKS_PER_STEP != 0) return false;
        int step = f.ticks / TICKS_PER_STEP;
        if (step > STEPS) {
            land(f);
            return true;
        }
        double t = (double) step / STEPS, angle = Math.PI / 2 * t * t; // speeds up like a real fall
        double[] q = {f.fz * Math.sin(angle / 2), 0, -f.fx * Math.sin(angle / 2), Math.cos(angle / 2)};
        for (int i = 0; i < f.parts.size(); i++) {
            Part p = f.parts.get(i);
            double[] at = turn(f, p.from.getX() - f.px, p.from.getY() - f.py, p.from.getZ() - f.pz, angle);
            run(f.level, "data merge entity @e[type=block_display,tag=" + f.tag + "_" + i + ",limit=1] {start_interpolation:0,"
                    + "interpolation_duration:" + TICKS_PER_STEP + ",transformation:{translation:" + floats(at)
                    + ",left_rotation:" + floats(q) + "}}");
            if (p.log) catchPlayers(f, p, angle);
        }
        return false;
    }

    private static double[] centre(Fall f, Part p, double angle) {
        double[] c = turn(f, p.from.getX() + 0.5 - f.px, p.from.getY() + 0.5 - f.py, p.from.getZ() + 0.5 - f.pz, angle);
        return new double[] {c[0] + f.px, c[1] + f.py, c[2] + f.pz};
    }

    /** Anyone the trunk hits is dragged down with it. */
    private static void catchPlayers(Fall f, Part p, double angle) {
        double[] c = centre(f, p, angle);
        for (ServerPlayer player : f.level.players()) {
            if (player.isCreative() || player.isSpectator() || player.isDeadOrDying()) continue;
            boolean hit = Math.abs(player.getX() - c[0]) < 0.8 && Math.abs(player.getZ() - c[2]) < 0.8
                    && c[1] > player.getY() - 0.5 && c[1] < player.getY() + 2.3;
            if (hit) f.carried.add(player.getUUID());
            if (f.carried.contains(player.getUUID()) && hit)
                run(f.level, "tp " + player.getScoreboardName() + " " + num(c[0]) + " " + num(Math.max(f.py, c[1] - 1)) + " " + num(c[2]));
        }
    }

    private static void land(Fall f) {
        run(f.level, "kill @e[type=block_display,tag=" + f.tag + "]");
        for (Part p : f.parts) {
            if (!p.log) continue;
            double[] c = centre(f, p, Math.PI / 2);
            BlockPos at = BlockPos.containing(c[0], c[1] + 0.01, c[2]);
            for (int i = 0; i < 4 && !f.level.getBlockState(at).canBeReplaced(); i++) at = at.above();
            for (int i = 0; i < 6 && f.level.getBlockState(at.below()).canBeReplaced(); i++) at = at.below();
            BlockState state = p.state;
            if (state.hasProperty(RotatedPillarBlock.AXIS))
                state = state.setValue(RotatedPillarBlock.AXIS, f.fx != 0 ? Direction.Axis.X : Direction.Axis.Z);
            if (f.level.getBlockState(at).canBeReplaced()) f.level.setBlock(at, state, 3);
            else net.minecraft.world.level.block.Block.popResource(f.level, at,
                    new net.minecraft.world.item.ItemStack(p.state.getBlock()));
        }
        Extras.scatterLeaves(f.level, BlockPos.containing(f.px + f.fx * 4, f.py, f.pz + f.fz * 4));
        for (ServerPlayer player : f.level.players())
            if (f.carried.contains(player.getUUID()))
                player.hurtServer(f.level, f.level.damageSources().generic(), 1000.0f);
    }

    private static void display(ServerLevel level, double x, double y, double z, String block, String tags,
                                double[] move, double[] rotation, double[] scale) {
        run(level, "summon block_display " + num(x) + " " + num(y) + " " + num(z) + " {block_state:{Name:\"" + block + "\"},Tags:[\""
                + tags + "\"],transformation:{translation:" + floats(move) + ",left_rotation:" + floats(rotation)
                + ",scale:" + floats(scale) + ",right_rotation:[0f,0f,0f,1f]}}");
    }

    private static String num(double d) { return String.format(Locale.ROOT, "%.3f", d); }

    private static String floats(double[] values) {
        StringJoiner out = new StringJoiner(",", "[", "]");
        for (double v : values) out.add(num(v) + "f");
        return out.toString();
    }

    private static void run(ServerLevel level, String command) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
    }
}
