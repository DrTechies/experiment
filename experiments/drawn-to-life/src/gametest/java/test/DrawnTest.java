package test;

import com.mojang.blaze3d.platform.InputConstants;
import drawntolife.Doodle;
import drawntolife.client.DrawScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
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

            context.waitTicks(200);
            open(context);
            context.runOnClient(mc -> {
                DrawScreen s = (DrawScreen) mc.gui.screen();
                s.setColor(2);
                stroke(s, 10, 44, 17, 38, 25, 40, 39, 41, 53, 40, 67, 41, 71, 48, 73, 58, 68, 67, 58, 69, 44, 67, 28, 68, 16, 66, 10, 59, 8, 51, 11, 43);
                stroke(s, 18, 67, 16, 77, 17, 86, 14, 96);
                stroke(s, 28, 69, 30, 79, 28, 87, 30, 95);
                stroke(s, 55, 69, 53, 79, 53, 87, 51, 96);
                stroke(s, 66, 67, 66, 77, 69, 87, 68, 95);
                stroke(s, 61, 42, 63, 35, 63, 27, 66, 21, 74, 18, 84, 17, 85, 24, 90, 30, 86, 35, 78, 40, 72, 46);
                stroke(s, 75, 25, 77, 24, 78, 25, 77, 26, 75, 25, 77, 25);
                s.setColor(1);
                stroke(s, 67, 20, 71, 13, 75, 5, 79, 11, 84, 17, 76, 19, 67, 20);
                stroke(s, 70, 17, 73, 12, 74, 17, 76, 9, 77, 17, 80, 13, 81, 16);
            });
            context.waitTicks(5);
            film(context, 0);
            context.runOnClient(mc -> ((DrawScreen) mc.gui.screen()).finish());
            for (int i = 1; i <= 90; i++) {
                if (i == 35) context.getInput().holdKey(options -> options.keyDown);
                if (i == 60) context.getInput().releaseKey(options -> options.keyDown);
                context.waitTicks(2);
                film(context, i);
            }
            check(server, "the horsie is born", s -> s.getEntitiesOfClass(Doodle.class, AREA, d -> true).size() == 1);
        }
    }

    private static void film(ClientGameTestContext context, int i) {
        context.takeScreenshot(TestScreenshotOptions.of(String.format("f%03d", i)).disableCounterPrefix().withSize(1280, 720));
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
