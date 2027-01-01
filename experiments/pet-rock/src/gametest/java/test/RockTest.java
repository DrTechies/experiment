package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import petrock.PetRock;
import petrock.Rock;

public class RockTest implements FabricClientGameTest {
    private static final AABB AREA = new AABB(-60, 90, -60, 60, 140, 60);

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule send_command_feedback false");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0 100 0 0 0");
            server.runCommand("fill -30 99 -30 30 99 45 minecraft:grass_block");
            server.runCommand("tp @a 0.5 100 0.5 0 33");
            server.runCommand("gamemode survival @a");
            server.runCommand("summon petrock:rock 0.5 100 2.5 {Rotation:[180f,0f]}");
            context.waitTicks(220);
            context.takeScreenshot("1-rock");

            use(context);
            context.waitTicks(10);
            context.takeScreenshot("2-kneeling");
            context.waitTicks(30);
            check(server, "picked up into the hand", (l, p) -> p.getMainHandItem().is(PetRock.ROCK_ITEM) && rocks(l) == 0);
            server.runCommand("tp @a 0.5 100 0.5 0 10");
            context.waitTicks(20);
            context.takeScreenshot("3-held");
            context.getInput().pressKey(o -> o.keyJump);
            context.waitTicks(5);
            context.takeScreenshot("4-jumped");
            context.waitTicks(30);

            use(context);
            context.waitTicks(20);
            check(server, "a tap puts him down", (l, p) -> p.getMainHandItem().isEmpty() && rocks(l) == 1);

            server.runCommand("tp @a 0.5 100 0.5 0 35");
            context.waitTicks(10);
            use(context);
            context.waitTicks(40);
            server.runCommand("tp @a 0.5 100 0.5 0 -25");
            context.waitTicks(10);
            context.getInput().holdKey(o -> o.keyUse);
            context.waitTicks(31);
            context.getInput().holdKey(o -> o.keyAttack);
            context.waitTicks(20);
            context.takeScreenshot("5-charging");
            context.getInput().releaseKey(o -> o.keyAttack);
            context.getInput().releaseKey(o -> o.keyUse);
            context.waitTicks(80);
            check(server, "thrown, and it cost one hidden heart", (l, p) -> {
                System.out.println("MLMC landed " + l.getEntitiesOfClass(Rock.class, AREA).get(0).position() + " hearts " + PetRock.hearts(p));
                return PetRock.hearts(p) == 58 && l.getEntitiesOfClass(Rock.class, AREA).get(0).getZ() > 4;
            });

            server.runCommand("kill @e[type=item]");
            server.runCommand("tp @e[type=petrock:rock] 0.5 100 2.5 180 0");
            server.runCommand("tp @a 0.5 100 -0.5 0 15");
            server.runCommand("time set night");
            context.waitTicks(20);
            server.runCommand("time set day");
            context.waitTicks(48);
            context.takeScreenshot("6-hat-falling");
            context.waitTicks(40);
            context.takeScreenshot("7-birthday");

            server.runCommand("setblock 0 100 1 petrock:candly_cake");
            context.waitTicks(10);
            context.takeScreenshot("8-cake");
            server.runCommand("tp @a 0.5 100 11 0 10");
            context.waitTicks(45);
            check(server, "cake still there before 3 seconds", (l, p) -> l.getBlockState(new BlockPos(0, 100, 1)).is(PetRock.CAKE));
            context.waitTicks(50);
            check(server, "cake gone after 4 seconds", (l, p) -> l.getBlockState(new BlockPos(0, 100, 1)).isAir());

            server.runCommand("setblock 0 100 2 minecraft:water");
            context.waitTicks(20);
            check(server, "he gets wet", (l, p) -> l.getEntitiesOfClass(Rock.class, AREA).get(0).wet());
            server.runCommand("setblock 0 100 2 minecraft:air");
            server.runCommand("tp @a 0.5 100 0.5 0 30");
            context.waitTicks(20);
            context.takeScreenshot("9-wet");

            server.runCommand("kill @e[type=petrock:rock]");
            context.waitTicks(10);
            check(server, "you die with him", (l, p) -> !p.isAlive());
        }
    }

    private static void use(ClientGameTestContext context) { context.getInput().pressKey(o -> o.keyUse); }

    private static int rocks(ServerLevel level) { return level.getEntitiesOfClass(Rock.class, AREA).size(); }

    private interface Check { boolean test(ServerLevel level, ServerPlayer player); }

    private static void check(TestServerContext server, String what, Check check) {
        server.runOnServer(s -> {
            boolean ok = check.test(s.overworld(), s.getPlayerList().getPlayers().get(0));
            System.out.println("MLMC " + (ok ? "ok " : "FAILED ") + what);
        });
    }
}
