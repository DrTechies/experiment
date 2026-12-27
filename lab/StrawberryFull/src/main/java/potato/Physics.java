package potato;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class Physics implements ModInitializer {
    private static final int CHOPS = 4;          // times a tree must be broken before it falls
    private static final int PUNCHES = 8;        // bare-hand hits before hands bleed
    private static final int MAX_LOGS = 200;

    private record Spot(UUID player, BlockPos pos) {}

    private final Map<Spot, Integer> chops = new HashMap<>();
    private final Map<UUID, Integer> punches = new HashMap<>();

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> {
            if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer p) || p.isCreative()) return true;

            boolean glass = state.getBlock().getDescriptionId().contains("glass");
            boolean tree = state.is(BlockTags.LOGS) && !findTree(level, pos).isEmpty();
            if (!glass && !tree) return true;

            int need = glass ? 2 : CHOPS;
            Spot spot = new Spot(p.getUUID(), pos.immutable());
            boolean notched = state.is(NotchedLog.block);
            NotchedLog.Wood wood = notched ? state.getValue(NotchedLog.WOOD) : NotchedLog.woodOf(state);
            int hit = notched ? state.getValue(NotchedLog.STAGE) + 1 : chops.merge(spot, 1, Integer::sum);
            if (tree && wood != null && hit < need) {
                // a real gash in the trunk instead of the flat crack overlay
                level.setBlock(pos, NotchedLog.block.defaultBlockState()
                        .setValue(NotchedLog.WOOD, wood).setValue(NotchedLog.STAGE, hit), 3);
                level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(state));
                TreeFx.remember(level, pos);
                chops.remove(spot);
                return false;
            }
            if (hit < need) {
                if (glass) level.destroyBlockProgress(pos.hashCode(), pos, Math.min(9, hit * 9 / need + 3));
                return false;
            }
            chops.remove(spot);
            if (glass) level.destroyBlockProgress(pos.hashCode(), pos, -1);

            if (glass) {
                if (p.getMainHandItem().isEmpty()) hurt(level, p, 4.0f);
                return true;
            }
            fell(level, p, pos);
            return false;
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer p
                    && !p.isCreative() && p.getMainHandItem().isEmpty()) {
                BlockState state = level.getBlockState(pos);
                boolean soft = state.is(BlockTags.DIRT) || state.is(BlockTags.LEAVES);
                if (!soft && punches.merge(p.getUUID(), 1, Integer::sum) >= PUNCHES) {
                    punches.put(p.getUUID(), 0);
                    hurt(level, p, 1.0f);
                }
            }
            return InteractionResult.PASS;
        });
    }

    private static void hurt(ServerLevel level, ServerPlayer p, float amount) {
        p.hurtServer(level, level.damageSources().generic(), amount);
        Vec3 look = p.getLookAngle();
        Blood.spray(level, p.getX() + look.x * 0.6, p.getEyeY() - 0.45, p.getZ() + look.z * 0.6, (int) (amount * 14),
                (float) look.x, (float) look.z);
    }

    /** Connected logs from here upward. Empty unless it touches natural leaves, so log houses are safe. */
    private static List<BlockPos> findTree(ServerLevel level, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> logs = new ArrayList<>();
        boolean leaves = false;
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && logs.size() < MAX_LOGS) {
            BlockPos at = queue.poll();
            logs.add(at);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = 0; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos next = at.offset(dx, dy, dz);
                        BlockState s = level.getBlockState(next);
                        if (s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT)
                                && !s.getValue(LeavesBlock.PERSISTENT)) leaves = true;
                        if (s.is(BlockTags.LOGS) && seen.add(next)) queue.add(next);
                    }
        }
        return leaves ? logs : List.of();
    }

    private void fell(ServerLevel level, ServerPlayer p, BlockPos base) {
        List<BlockPos> logs = findTree(level, base);
        BlockPos root = base.below();
        if (level.getBlockState(root).is(BlockTags.DIRT))
            level.setBlock(root, Blocks.ROOTED_DIRT.defaultBlockState(), 3);
        TreeFx.fell(level, p, base, logs);
        hurt(level, p, 3.0f); // a heart and a half
    }
}
