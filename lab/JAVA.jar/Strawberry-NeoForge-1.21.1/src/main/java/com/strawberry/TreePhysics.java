package com.strawberry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/** Natural-leaf-aware connected-tree detection, adapted from Strawberry 2.6. */
final class TreePhysics {
    private static final int MAX_TRUNK_BLOCKS = 200;
    private TreePhysics() {}

    static void releaseConnectedTrunk(ServerLevel level, BlockPos brokenPos, ServerPlayer player) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> trunk = new ArrayList<>();
        boolean naturalLeaves = false;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) queue.add(brokenPos.offset(dx, dy, dz));
                }
            }
        }

        while (!queue.isEmpty() && trunk.size() < MAX_TRUNK_BLOCKS) {
            BlockPos pos = queue.remove();
            if (!visited.add(pos)) continue;
            BlockState state = level.getBlockState(pos);

            if (state.is(BlockTags.LEAVES)
                    && state.hasProperty(LeavesBlock.PERSISTENT)
                    && !state.getValue(LeavesBlock.PERSISTENT)) {
                naturalLeaves = true;
                continue;
            }
            if (!state.is(BlockTags.LOGS)) continue;

            trunk.add(pos.immutable());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 || dy != 0 || dz != 0) queue.add(pos.offset(dx, dy, dz));
                    }
                }
            }
        }

        if (!naturalLeaves || trunk.size() < 3) return;
        for (BlockPos pos : trunk) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS)) FallingBlockEntity.fall(level, pos, state);
        }
    }
}