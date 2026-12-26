package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import potato.Fluid;

/** Starts the real game, sets up each feature and photographs it. */
public class Screens implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("time set noon");
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance 1000 3 true");
            server.runCommand("fill -8 99 -8 8 99 14 minecraft:stone");
            server.runCommand("fill -8 100 -8 8 112 14 minecraft:air");
            // a tree straight ahead
            server.runCommand("fill 0 100 3 0 104 3 minecraft:oak_log");
            server.runCommand("fill -2 104 1 2 106 5 minecraft:oak_leaves replace minecraft:air");
            server.runCommand("tp @a 0.5 100 1.2 0 12");
            context.waitTicks(60);
            context.takeScreenshot("1-tree-before");
            chop(server);
            chop(server);
            context.waitTicks(30);
            context.takeScreenshot("2-tree-two-chops");
            chop(server);
            context.waitTicks(30);
            context.takeScreenshot("3-tree-three-chops");

            // bare hands bleeding onto the floor
            server.runCommand("tp @a -4.5 100 1.0 0 55");
            context.waitTicks(10);
            server.runOnServer(s -> {
                ServerPlayer p = s.getPlayerList().getPlayers().get(0);
                for (int i = 0; i < 17; i++)
                    net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.invoker().interact(p, p.level(),
                            net.minecraft.world.InteractionHand.MAIN_HAND, new BlockPos(0, 99, 3),
                            net.minecraft.core.Direction.UP);
            });
            context.waitTicks(6);
            check(context, Fluid.class, 2, "blood");
            context.takeScreenshot("4-blood-falling");
            context.waitTicks(100);
            context.takeScreenshot("5-blood-on-ground");

            server.runCommand("fill 3 99 3 7 99 9 minecraft:water");
            server.runCommand("weather rain");
            server.runCommand("tp @a 1.0 101 2.0 -40 28");
            context.waitTicks(160);
            check(context, Fluid.class, 0, "rain");
            context.takeScreenshot("6-rain");
            server.runCommand("weather thunder");
            server.runCommand("tp @a 5.5 100 0.3 0 24");
            context.waitTicks(120);
            check(context, Fluid.class, 3, "wave-spray");
            context.takeScreenshot("7-storm-edge");
            context.waitTicks(9);
            context.takeScreenshot("8-storm-edge-later");
            context.waitTicks(9);
            context.takeScreenshot("9-storm-edge-later");
        }
    }

    private static void chop(TestServerContext server) {
        server.runOnServer(s -> s.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(new BlockPos(0, 101, 3)));
    }

    private static void check(ClientGameTestContext context, Class<?> ignored, int kind, String what) {
        int n = context.computeOnClient(c -> Fluid.count(kind));
        System.out.println("STRAWBERRY-CHECK " + what + " drops=" + n);
        if (n == 0) throw new AssertionError("no " + what + " drops");
    }
}
