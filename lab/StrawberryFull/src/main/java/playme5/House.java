package playme5;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class House implements ModInitializer {
    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
                Commands.literal("playme5")
                        .then(Commands.literal("house").executes(c -> build(c.getSource(), 0)))
                        .then(Commands.literal("sit").executes(c -> sit(c.getSource())))
                        .then(Commands.literal("stand").executes(c -> stand(c.getSource())))
                        .then(Commands.literal("clear")
                                .then(Commands.literal("confirm").executes(c -> build(c.getSource(), 50))))));
    }

    private static int sit(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        BlockPos at = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-5, -1, -5), at.offset(5, 2, 5))) {
            if (!level.getBlockState(p).is(Blocks.SMOOTH_QUARTZ)) continue;
            String name = player.getScoreboardName();
            run(source, "summon armor_stand " + (p.getX() + 0.5) + " " + (p.getY() + 1.0) + " " + (p.getZ() + 0.5)
                    + " {Invisible:1b,Marker:1b,NoGravity:1b,Tags:[\"seat_" + name + "\"]}");
            run(source, "ride " + name + " mount @e[type=armor_stand,tag=seat_" + name + ",limit=1]");
            return 1;
        }
        return 0;
    }

    private static int stand(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String name = source.getPlayerOrException().getScoreboardName();
        run(source, "ride " + name + " dismount");
        run(source, "kill @e[type=armor_stand,tag=seat_" + name + "]");
        return 1;
    }

    private static void run(CommandSourceStack source, String command) {
        var server = source.getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withLevel(source.getLevel()).withSuppressedOutput(), command);
    }

    /** clear = half the width of the area to empty first; 0 only clears the house itself. */
    private static int build(CommandSourceStack source, int clear) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.isCreative()) {
            source.sendSuccess(() -> Component.literal("Creative mode only"), false);
            return 0;
        }
        ServerLevel level = source.getLevel();
        BlockPos o = player.blockPosition().offset(3, 0, 0);
        if (clear > 0) fill(level, o, -clear, 0, -clear, clear - 1, 30, clear - 1, Blocks.AIR);

        fill(level, o, 0, -1, -4, 8, -1, 4, Blocks.SPRUCE_PLANKS);  // floor
        fill(level, o, 0, 0, -4, 8, 4, 4, Blocks.OAK_PLANKS);       // shell
        fill(level, o, 1, 0, -3, 7, 3, 3, Blocks.AIR);              // hollow
        fill(level, o, 2, 1, -4, 6, 2, -4, Blocks.GLASS);
        fill(level, o, 2, 1, 4, 6, 2, 4, Blocks.GLASS);
        fill(level, o, 0, 0, 0, 0, 1, 0, Blocks.AIR);               // doorway
        fill(level, o, 7, 1, -1, 7, 2, 1, Blocks.OBSIDIAN);         // TV
        fill(level, o, 7, 0, -1, 7, 0, 1, Blocks.SPRUCE_PLANKS);    // TV stand
        fill(level, o, 3, 0, -1, 3, 0, 1, Blocks.SMOOTH_QUARTZ);    // sofa
        fill(level, o, 4, 3, 0, 4, 3, 0, Blocks.GLOWSTONE);
        source.sendSuccess(() -> Component.literal("House built. Look at the TV and press E, or at the sofa and press G."), false);
        return 1;
    }

    private static void fill(ServerLevel level, BlockPos o, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(x1, y1, z1), o.offset(x2, y2, z2)))
            level.setBlock(p, block.defaultBlockState(), 2);
    }
}
