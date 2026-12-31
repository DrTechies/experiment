package test;

import com.mojang.blaze3d.platform.InputConstants;
import drawntolife.Doodle;
import drawntolife.client.DrawScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Opens the sketchbook with the use key, scribbles with the mouse handlers, and checks what comes to life. */
public class DrawnTest implements FabricClientGameTest {
    private static final AABB AREA = new AABB(-60, 90, -60, 60, 140, 60);

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0 100 0 0 10");
            server.runCommand("fill -30 99 -30 30 99 45 minecraft:grass_block");
            server.runCommand("tp @a 0 100 0 0 10");
            server.runCommand("item replace entity @a weapon.mainhand with drawntolife:sketchbook");
            server.runCommand("gamerule send_command_feedback false");
            context.waitTicks(60);

            // a wonky four-legged thing with a head, in blue with a red hat
            open(context);
            context.runOnClient(mc -> {
                DrawScreen s = (DrawScreen) mc.gui.screen();
                s.setColor(2);
                stroke(s, 22, 45, 30, 35, 68, 37, 74, 52, 66, 65, 28, 63, 22, 45);
                stroke(s, 30, 63, 27, 90);
                stroke(s, 40, 64, 42, 90);
                stroke(s, 57, 65, 54, 90);
                stroke(s, 66, 64, 70, 90);
                stroke(s, 68, 38, 70, 20, 86, 18, 90, 32, 74, 45);
                stroke(s, 78, 26, 80, 27);
                s.setColor(1);
                stroke(s, 70, 19, 76, 6, 87, 17);
            });
            context.waitTicks(5);
            context.takeScreenshot("1-canvas");
            context.runOnClient(mc -> ((DrawScreen) mc.gui.screen()).finish());
            context.waitTicks(40);
            check(server, "a doodle came to life", s -> s.getEntitiesOfClass(Doodle.class, AREA, d -> d.drawing().length() > 40).size() == 1);
            server.runCommand("tp @a 0 100 -4 0 8");
            context.waitTicks(30);
            context.takeScreenshot("2-creature");
            server.runCommand("tp @a 0 100 12 180 8");
            context.waitTicks(120);
            check(server, "it follows its artist", s -> s.getEntitiesOfClass(Doodle.class, AREA, d -> true).get(0).distanceToSqr(0, 100, 12) < 40);
            context.takeScreenshot("3-followed");

            // a bridge with a hump, starting at the player's feet and heading south
            server.runCommand("kill @e[type=drawntolife:doodle]");
            server.runCommand("tp @a 0 100 0 0 0");
            context.waitTicks(20);
            open(context);
            context.runOnClient(mc -> {
                DrawScreen s = (DrawScreen) mc.gui.screen();
                s.setBridge(true);
                s.setColor(5);
                stroke(s, 5, 80, 25, 65, 48, 57, 72, 66, 92, 80);
                s.setColor(1);
                stroke(s, 8, 72, 27, 55, 48, 46, 70, 56, 88, 71);
            });
            context.takeScreenshot("4-bridge-canvas");
            context.runOnClient(mc -> ((DrawScreen) mc.gui.screen()).finish());
            context.waitTicks(40);
            check(server, "the bridge exists", s -> !s.getBlockState(new BlockPos(0, 99 + 9, 18)).isAir() || !s.getBlockState(new BlockPos(0, 99 + 10, 18)).isAir());
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 30 115 16 facing 0 104 17");
            context.waitTicks(40);
            context.takeScreenshot("5-bridge");
        }
    }

    private static void open(ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof DrawScreen)) throw new AssertionError("MLMC FAILED the sketchbook did not open");
        });
    }

    /** Drags the mouse along canvas points (0-99), going through the screen's own mouse handlers. */
    private static void stroke(DrawScreen screen, int... xy) {
        int size = Math.max(100, Math.min(screen.height - 70, screen.width - 200));
        int left = (screen.width - size) / 2, top = 24;
        MouseButtonInfo button = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
        for (int i = 0; i + 1 < xy.length; i += 2) {
            int steps = i == 0 ? 1 : 8;
            for (int k = 1; k <= steps; k++) {
                double x = i == 0 ? xy[0] : xy[i - 2] + (xy[i] - xy[i - 2]) * k / 8.0;
                double y = i == 0 ? xy[1] : xy[i - 1] + (xy[i + 1] - xy[i - 1]) * k / 8.0;
                MouseButtonEvent event = new MouseButtonEvent(left + (x + 0.5) * size / 100, top + (y + 0.5) * size / 100, button);
                if (i == 0) screen.mouseClicked(event, false);
                else screen.mouseDragged(event, 0, 0);
            }
        }
        screen.mouseReleased(new MouseButtonEvent(0, 0, button));
    }

    private interface Check { boolean test(net.minecraft.server.level.ServerLevel level); }

    private static void check(TestServerContext server, String what, Check check) {
        server.runOnServer(s -> {
            boolean ok = check.test(s.overworld());
            System.out.println("MLMC " + (ok ? "ok " : "FAILED ") + what);
            if (!ok) throw new AssertionError(what);
        });
    }
}
