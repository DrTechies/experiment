package com.ps5;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class HouseMod implements ModInitializer {
    private static final String BUILT_TAG = "ps5mod_home_built";

    private static void run(ServerPlayer player, String command) {
        MinecraftServer server = player.level().getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(),
                "execute as " + player.getStringUUID() + " at @s run " + command
        );
    }

    private static void stand(ServerPlayer player) {
        String tag = "ps5_" + player.getStringUUID().substring(0, 8);
        run(player, "ride @s dismount");
        run(player, "kill @e[type=armor_stand,tag=" + tag + "]");
    }

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(HouseMod::buildForNewPlayers);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            dispatcher.register(Commands.literal("ps5stand").executes(context -> {
                stand(context.getSource().getPlayerOrException());
                return 1;
            }));

            dispatcher.register(Commands.literal("ps5sit")
                    .then(Commands.argument("x", IntegerArgumentType.integer())
                    .then(Commands.argument("y", IntegerArgumentType.integer())
                    .then(Commands.argument("z", IntegerArgumentType.integer()).executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        BlockPos seat = new BlockPos(
                                IntegerArgumentType.getInteger(context, "x"),
                                IntegerArgumentType.getInteger(context, "y"),
                                IntegerArgumentType.getInteger(context, "z")
                        );
                        String id = BuiltInRegistries.BLOCK.getKey(
                                player.level().getBlockState(seat).getBlock()).getPath();
                        if (!id.endsWith("_stairs") || !seat.closerThan(player.blockPosition(), 10)) {
                            context.getSource().sendFailure(Component.literal("No nearby sofa seat found."));
                            return 0;
                        }
                        stand(player);
                        String tag = "ps5_" + player.getStringUUID().substring(0, 8);
                        run(player, "summon armor_stand " + (seat.getX() + 0.5) + " "
                                + (seat.getY() + 0.5) + " " + (seat.getZ() + 0.5)
                                + " {Invisible:1b,Marker:1b,NoGravity:1b,Tags:[\"" + tag + "\"]}");
                        run(player, "ride @s mount @e[type=armor_stand,tag=" + tag + ",limit=1]");
                        return 1;
                    })))));

            dispatcher.register(Commands.literal("ps5house").executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                if (build((ServerLevel) player.level(), player.blockPosition())) {
                    player.addTag(BUILT_TAG);
                    context.getSource().sendSuccess(
                            () -> Component.literal("PlayMe5 living room built nearby."), false);
                    return 1;
                }
                context.getSource().sendFailure(Component.literal(
                        "The small house footprint is occupied. Move to a clear area and run /ps5house again."
                ));
                return 0;
            }));
        });
    }

    private static void buildForNewPlayers(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                if (player.entityTags().contains(BUILT_TAG)) continue;
                if (build(level, player.blockPosition())) {
                    player.addTag(BUILT_TAG);
                    player.sendSystemMessage(Component.literal("Your PlayMe5 living room is ready nearby. Press E to power on the TV."));
                }
            }
        }
    }

    private static boolean build(ServerLevel level, BlockPos playerPos) {
        // Place the living room beside the player; never clear a large world area.
        BlockPos center = playerPos.offset(10, 0, 8);
        BlockPos origin = center.offset(-5, -1, -4);

        // Refuse to build through an existing structure. The footprint is only 11 x 9 x 6.
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 8; z++) {
                for (int y = 1; y <= 5; y++) {
                    if (!level.getBlockState(origin.offset(x, y, z)).isAir()) return false;
                }
            }
        }

        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 8; z++) {
                set(level, origin.offset(x, 0, z), Blocks.OAK_PLANKS);
                set(level, origin.offset(x, 5, z), Blocks.SPRUCE_PLANKS);
                if (x == 0 || x == 10 || z == 0 || z == 8) {
                    for (int y = 1; y <= 4; y++) {
                        boolean window = (y == 2 || y == 3)
                                && ((x == 0 || x == 10) && z >= 2 && z <= 6
                                || z == 0 && (x == 2 || x == 3 || x == 7 || x == 8));
                        set(level, origin.offset(x, y, z), window ? Blocks.GLASS : Blocks.CONCRETE.white());
                    }
                }
            }
        }

        // Front entrance.
        set(level, origin.offset(5, 1, 0), Blocks.AIR);
        set(level, origin.offset(5, 2, 0), Blocks.AIR);

        // Screen and low stand.
        for (int x = 3; x <= 7; x++) {
            for (int y = 2; y <= 4; y++) set(level, origin.offset(x, y, 7), Blocks.CONCRETE.black());
            set(level, origin.offset(x, 1, 7), Blocks.DARK_OAK_PLANKS);
        }

        // Three-seat sofa with a red rug.
        for (int x = 3; x <= 7; x++) {
            set(level, origin.offset(x, 1, 3), Blocks.OAK_STAIRS);
            for (int z = 4; z <= 5; z++) set(level, origin.offset(x, 1, z), Blocks.CARPET.red());
        }

        // Small console pedestal and gentle room lights.
        set(level, origin.offset(8, 1, 7), Blocks.QUARTZ_PILLAR);
        set(level, origin.offset(2, 4, 4), Blocks.GLOWSTONE);
        set(level, origin.offset(8, 4, 4), Blocks.GLOWSTONE);
        return true;
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), 3);
    }
}
