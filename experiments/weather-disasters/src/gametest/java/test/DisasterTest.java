package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.LightningBolt;
import weatherdisasters.Storms;
import weatherdisasters.client.WeatherClient;

/** Starts the real game, switches each disaster on through the command, checks it did something and photographs it. */
public class DisasterTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0 100 0");
            server.runCommand("fill -40 99 -40 40 99 40 minecraft:grass_block");
            server.runCommand("tp @a 0 100 0 0 10");
            // a little house and some trees to be hit
            server.runCommand("fill -5 100 12 5 104 20 minecraft:oak_planks hollow");
            server.runCommand("fill -1 100 12 1 102 12 minecraft:air");
            server.runCommand("fill -6 105 11 6 105 21 minecraft:spruce_planks");
            for (int x : new int[] {-14, 14}) {
                server.runCommand("fill " + (x - 2) + " 103 8 " + (x + 2) + " 105 12 minecraft:oak_leaves[persistent=true]");
                server.runCommand("fill " + x + " 100 10 " + x + " 104 10 minecraft:oak_log");
            }
            server.runCommand("disaster false natural");
            server.runCommand("gamerule send_command_feedback false");
            context.waitTicks(60);

            // flood: seen from above
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 0 100 0");
            server.runCommand("execute positioned 0 100 0 run disaster true flood");
            context.waitTicks(20);
            server.runCommand("tp @a -20 112 -10 -45 25");
            context.waitTicks(700);
            server.runOnServer(s -> log("flood level " + Storms.floodY, Storms.floodY > 103));
            context.takeScreenshot("1-flood");
            server.runCommand("tp @a -3 105.2 1 -10 12");
            context.waitTicks(20);
            context.takeScreenshot("2-flood-close");
            server.runCommand("disaster false flood");
            context.waitTicks(400);
            server.runOnServer(s -> log("flood gone", Float.isNaN(Storms.floodY)));

            // tornado
            server.runCommand("tp @a 0 108 -30 0 0");
            server.runCommand("summon minecraft:pig 8 100 0 {Tags:[\"t\"]}");
            server.runCommand("disaster true tornado");
            context.waitTicks(10);
            server.runOnServer(s -> Storms.tornado = new net.minecraft.world.phys.Vec3(0, 100, 8));
            context.waitTicks(30);
            context.takeScreenshot("3-tornado");
            context.waitTicks(60);
            context.takeScreenshot("4-tornado-debris");
            server.runCommand("disaster false tornado");

            server.runCommand("tp @a 0 106 -22 0 5");
            server.runCommand("disaster true lightning");
            int bolts = 0;
            for (int i = 0; i < 40; i++) {
                context.waitTicks(3);
                int now = context.computeOnClient(mc -> {
                    int n = 0;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof LightningBolt) n++;
                    return n;
                });
                if (now > 0 && bolts == 0) context.takeScreenshot("5-lightning");
                bolts += now;
            }
            int seen = bolts;
            server.runOnServer(s -> log("lightning seen " + seen, seen > 0));
            server.runCommand("disaster false lightning");

            server.runCommand("tp @a 0 101 0 0 0");
            server.runCommand("disaster true hail");
            context.waitTicks(100);
            context.takeScreenshot("6-hail");
            server.runCommand("disaster false hail");

            server.runCommand("disaster true earthquake");
            context.waitTicks(100);
            context.takeScreenshot("7-earthquake");
            server.runCommand("disaster false all");
            context.waitTicks(20);
            context.runOnClient(mc -> log("client calm", WeatherClient.state.active() == 0));
        }
    }

    private static void log(String what, boolean ok) {
        System.out.println("MLMC " + (ok ? "ok " : "FAILED ") + what);
        if (!ok) throw new AssertionError(what);
    }
}
