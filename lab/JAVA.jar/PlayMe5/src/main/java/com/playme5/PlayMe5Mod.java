package com.playme5;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class PlayMe5Mod implements ModInitializer {
    private static final String BUILT_TAG = "playme5_home_built";
    private static final Block TV_SCREEN = BuiltInRegistries.BLOCK.get(
            Identifier.fromNamespaceAndPath("minecraft", "black_concrete"))
            .orElseThrow().value();

    @Override
    public void onInitialize() {
        // Each player receives one small, safe starter living-room build.
        // It clears only the house footprint, not a 100x100 area of the world.
        ServerTickEvents.END_SERVER_TICK.register(PlayMe5Mod::buildHomesForNewPlayers);
    }

    private static void buildHomesForNewPlayers(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                if (player.entityTags().contains(BUILT_TAG)) {
                    continue;
                }
                BlockPos anchor = player.blockPosition().offset(9, 0, 0);
                buildLivingRoom(level, anchor);
                player.addTag(BUILT_TAG);
            }
        }
    }

    private static void buildLivingRoom(ServerLevel level, BlockPos anchor) {
        int ax = anchor.getX();
        int ay = anchor.getY();
        int az = anchor.getZ();

        // A compact 9x7 room with a simple roof and doorway.
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                set(level, ax + x, ay - 1, az + z, Blocks.OAK_PLANKS);
                for (int y = 0; y <= 4; y++) {
                    boolean wall = Math.abs(x) == 4 || Math.abs(z) == 3;
                    if (wall) {
                        set(level, ax + x, ay + y, az + z, Blocks.OAK_PLANKS);
                    } else {
                        set(level, ax + x, ay + y, az + z, Blocks.AIR);
                    }
                }
                set(level, ax + x, ay + 5, az + z, Blocks.SPRUCE_PLANKS);
            }
        }

        // Door opening and windows.
        set(level, ax, ay, az - 3, Blocks.AIR);
        set(level, ax, ay + 1, az - 3, Blocks.AIR);
        set(level, ax - 4, ay + 2, az, Blocks.GLASS);
        set(level, ax + 4, ay + 2, az, Blocks.GLASS);

        // TV screen and sofa blocks facing one another.
        set(level, ax - 1, ay + 2, az + 3, TV_SCREEN);
        set(level, ax, ay + 2, az + 3, TV_SCREEN);
        set(level, ax + 1, ay + 2, az + 3, TV_SCREEN);
        set(level, ax - 1, ay, az - 1, Blocks.WOOL.brown());
        set(level, ax, ay, az - 1, Blocks.WOOL.brown());
        set(level, ax + 1, ay, az - 1, Blocks.WOOL.brown());
    }

    private static void set(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 3);
    }
}
