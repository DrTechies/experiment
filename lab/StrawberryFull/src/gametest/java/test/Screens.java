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

            // a spurt against a white wall: mid-air, settled with drips, then dried
            server.runCommand("fill 3 100 -2 8 102 -2 minecraft:smooth_quartz");
            server.runCommand("tp @a 7.6 100 -5.2 35 28");
            context.waitTicks(20);
            spurt(server);
            context.waitTicks(5);
            context.takeScreenshot("5b-blood-spurt");
            context.waitTicks(4);
            context.takeScreenshot("5c-blood-spurt-later");
            spurt(server);
            context.waitTicks(120);
            context.takeScreenshot("5d-blood-pool-and-drips");
            context.waitTicks(1100);
            check(context, Fluid.class, 2, "blood-still-there");
            context.takeScreenshot("5e-blood-dried");
            server.runCommand("fill 3 100 -2 8 102 -2 minecraft:air");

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

            // shapes: a hill of dirt, rock, obsidian and a trunk
            server.runCommand("weather clear");
            server.runCommand("time set 3000");
            server.runCommand("fill -8 100 -8 8 112 14 minecraft:air");
            server.runCommand("fill -8 99 -8 8 99 14 minecraft:stone");
            server.runCommand("fill -6 100 4 -2 100 8 minecraft:grass_block");
            server.runCommand("fill -5 101 5 -3 101 7 minecraft:grass_block");
            server.runCommand("setblock -4 102 6 minecraft:grass_block");
            server.runCommand("fill -1 100 6 0 101 6 minecraft:stone");
            server.runCommand("setblock 1 100 6 minecraft:obsidian");
            server.runCommand("fill 2 100 6 2 102 6 minecraft:oak_log");
            server.runCommand("fill 4 100 6 5 100 6 minecraft:oak_planks");
            server.runCommand("setblock 6 100 6 minecraft:sand");
            server.runCommand("setblock 4 101 6 minecraft:dirt");
            server.runCommand("tp @a 0.0 102.0 -0.5 0 18");
            context.waitTicks(100);
            context.takeScreenshot("a-shapes");
            server.runCommand("tp @a -7.5 101.5 1.5 -40 20");
            context.waitTicks(60);
            context.takeScreenshot("b-hill");

            // weight: stone slows survival players only, bedrock will not stay
            server.runCommand("clear @a");
            server.runCommand("tp @a 0.5 100 -4.5 0 0");
            context.waitTicks(30);
            double free = speed(server);
            server.runCommand("give @a minecraft:stone 64");
            server.runCommand("give @a minecraft:bedrock 1");
            context.waitTicks(30);
            double loaded = speed(server);
            boolean bedrock = server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0).getInventory()
                    .hasAnyMatching(i -> i.is(net.minecraft.world.item.Items.BEDROCK)));
            server.runCommand("gamemode creative @a");
            context.waitTicks(30);
            double creative = speed(server);
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("kill @e[type=item]");
            report("weight free=" + free + " loaded=" + loaded + " creative=" + creative + " bedrockKept=" + bedrock,
                    loaded < free * 0.9 && Math.abs(creative - free) < 0.001 && !bedrock);

            // punching with the real attack button
            server.runCommand("setblock 0 101 -3 minecraft:dirt");
            server.runCommand("tp @a 0.5 100 -4.5 0 7");
            context.waitTicks(30);
            context.getInput().holdKeyFor(o -> o.keyAttack, 30);
            context.waitTicks(10);
            boolean afterOne = present(server);
            context.takeScreenshot("c-after-hard-punch");
            context.getInput().holdKeyFor(o -> o.keyAttack, 1);
            context.waitTicks(10);
            boolean afterTwo = present(server);
            server.runCommand("setblock 0 101 -3 minecraft:stone");
            context.waitTicks(10);
            context.getInput().holdKeyFor(o -> o.keyAttack, 200);
            context.waitTicks(10);
            boolean stoneAfterHold = present(server);
            report("punch dirtAfterHard=" + afterOne + " dirtAfterTap=" + afterTwo + " stoneAfterLongHold=" + stoneAfterHold,
                    afterOne && !afterTwo && stoneAfterHold);

            // hands, wind-up and mobs
            server.runCommand("kill @e[type=item]");
            server.runCommand("setblock 0 101 -3 minecraft:air");
            server.runCommand("tp @a 0.5 100 -4.5 0 10");
            context.waitTicks(30);
            context.takeScreenshot("d-hand");
            server.runCommand("setblock 0 101 -3 minecraft:stone");
            context.waitTicks(10);
            context.getInput().holdKey(o -> o.keyAttack);
            context.waitTicks(30);
            context.takeScreenshot("e-hand-charged");
            context.getInput().releaseKey(o -> o.keyAttack);
            server.runCommand("setblock 0 101 -3 minecraft:air");
            server.runCommand("summon minecraft:cow -1.0 100 -1.0 {NoAI:1b,Rotation:[150f,0f]}");
            server.runCommand("summon minecraft:zombie 2.0 100 -1.0 {NoAI:1b,Rotation:[190f,0f]}");
            server.runCommand("time set noon");
            context.getInput().pressKey(o -> o.keyTogglePerspective);
            context.waitTicks(60);
            context.takeScreenshot("f-third-person");
            context.getInput().pressKey(o -> o.keyTogglePerspective);
            context.waitTicks(30);
            context.takeScreenshot("g-from-front");
        }
    }

    private static void spurt(TestServerContext server) {
        server.runOnServer(s -> potato.Blood.spray(s.overworld(), 5.5, 101.4, -3.4, 80, 0.15f, 1));
    }

    private static double speed(TestServerContext server) {
        return server.computeOnServer(s -> s.getPlayerList().getPlayers().get(0)
                .getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
    }

    private static boolean present(TestServerContext server) {
        return server.computeOnServer(s -> !s.overworld().getBlockState(new BlockPos(0, 101, -3)).isAir());
    }

    private static void report(String text, boolean ok) {
        System.out.println("STRAWBERRY-CHECK " + (ok ? "PASS " : "FAIL ") + text);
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
