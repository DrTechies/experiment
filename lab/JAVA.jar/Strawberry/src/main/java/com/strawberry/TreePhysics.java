package com.strawberry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

final class TreePhysics {
    private static final int MAX_TRUNK_BLOCKS = 64;

    private TreePhysics() {
    }

    static void releaseConnectedTrunk(ServerLevel level, BlockPos brokenPos) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> trunk = new ArrayList<>();

        // The original block has already broken. Seed the search with its neighbours.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        queue.add(brokenPos.offset(dx, dy, dz));
                    }
                }
            }
        }

        while (!queue.isEmpty() && trunk.size() < MAX_TRUNK_BLOCKS) {
            BlockPos current = queue.remove();
            if (!visited.add(current)) {
                continue;
            }

            BlockState state = level.getBlockState(current);
            if (!state.is(BlockTags.LOGS)) {
                continue;
            }

            trunk.add(current.immutable());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 || dy != 0 || dz != 0) {
                            queue.add(current.offset(dx, dy, dz));
                        }
                    }
                }
            }
        }

        // Leave isolated logs alone; only treat a connected group as a tree trunk.
        if (trunk.size() < 3) {
            return;
        }

        for (BlockPos logPos : trunk) {
            BlockState state = level.getBlockState(logPos);
            if (state.is(BlockTags.LOGS)) {
                FallingBlockEntity.fall(level, logPos, state);
            }
        }
    }
}
