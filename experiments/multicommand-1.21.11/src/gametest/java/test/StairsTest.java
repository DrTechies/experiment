package test;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Builds Stairs.mlmc with /mlmc, then clicks the button, climbs, comes down and finally shoots the button. */
public class StairsTest implements FabricClientGameTest {
    private static final BlockPos BUTTON = new BlockPos(3, 101, -3);
    private static final AABB AREA = new AABB(-20, 98, -25, 20, 115, 25);

    @Override
    public void runTest(ClientGameTestContext context) {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("mlmc");
        try (InputStream in = getClass().getResourceAsStream("/Stairs.mlmc")) {
            Files.createDirectories(folder);
            Files.copy(in, folder.resolve("Stairs.mlmc"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 0 100 0 180 0");
            server.runCommand("fill -30 99 -30 30 99 30 minecraft:grass_block");
            server.runCommand("tp @a 0 100 0 180 0");
            context.waitTicks(60);
            context.getInput().pressKey(options -> options.keyChat);
            context.waitTicks(5);
            context.getInput().typeChars("/mlmc Stairs");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(200);
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 12 110 8 facing 0 102 -8");
            context.waitTicks(40);
            check(server, "stairs start hidden", l -> l.getBlockState(new BlockPos(0, 100, -5)).isAir() && l.getBlockState(new BlockPos(0, 104, -9)).isAir());
            context.takeScreenshot("s1-hidden");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0 100 0");
            context.waitTicks(10);

            click(server);
            context.waitTicks(20);
            check(server, "click shows the stairs", l -> stairs(l, 0) && stairs(l, 4));
            log("a normal click fires no arrows: " + arrows(server), arrows(server) == 0);
            context.waitTicks(60);
            check(server, "stays open while nobody has climbed", l -> stairs(l, 0));
            server.runCommand("tp @a 0 105 -11");
            context.waitTicks(40);
            check(server, "stays open at the top", l -> stairs(l, 0));
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 12 110 8 facing 0 102 -8");
            server.runCommand("gamemode creative @a");
            context.takeScreenshot("s2-open");
            server.runCommand("tp @a 0 100 1");
            context.waitTicks(30);
            check(server, "hides again once you are down", l -> !stairs(l, 0) && !stairs(l, 4));

            // shot from the ground: the trap fires for two seconds, then stops
            server.runCommand("summon minecraft:pig 5 100 -1 {NoAI:1b}");
            shoot(server);
            context.waitTicks(25);
            int during = arrows(server);
            context.takeScreenshot("s3-trap");
            context.waitTicks(60);
            int after = arrows(server);
            context.waitTicks(40);
            int later = arrows(server);
            log("arrows fired " + during + " then " + after + " then " + later, after > 150 && later == after);
            check(server, "the arrows are deadly", l -> l.getEntitiesOfClass(Pig.class, AREA, Pig::isAlive).isEmpty());
            check(server, "shooting does not open the stairs", l -> !stairs(l, 0));

            // shot while somebody is at the top: nothing happens
            server.runCommand("kill @e[type=arrow]");
            context.waitTicks(5);
            log("arrows cleared " + arrows(server), true);
            server.runCommand("tp @a 0 105 -11");
            context.waitTicks(40);
            shoot(server);
            context.waitTicks(60);
            int safe = arrows(server);
            server.runOnServer(s -> {
                for (var a : s.overworld().getEntitiesOfClass(AbstractArrow.class, AREA, x -> true))
                    System.out.println("MLMC ok arrow at " + a.position() + " age " + a.tickCount + " moving " + a.getDeltaMovement());
                System.out.println("MLMC ok button " + s.overworld().getBlockState(BUTTON));
            });
            log("arrows while at the top " + safe, safe == 0);
        }
    }

    private interface Check { boolean test(ServerLevel level); }

    private static void check(TestServerContext server, String what, Check check) {
        server.runOnServer(s -> log(what, check.test(s.overworld())));
    }

    private static boolean stairs(ServerLevel level, int step) {
        return level.getBlockState(new BlockPos(0, 100 + step, -5 - step)).toString().contains("stone_brick_stairs");
    }

    private static void click(TestServerContext server) {
        server.runOnServer(s -> {
            BlockState state = s.overworld().getBlockState(BUTTON);
            ((ButtonBlock) state.getBlock()).press(state, s.overworld(), BUTTON, null);
        });
    }

    private static void shoot(TestServerContext server) {
        server.runCommand("summon minecraft:arrow 3.5 101.5 -1.5 {Motion:[0.0d,0.05d,-1.2d]}");
    }

    private static int arrows(TestServerContext server) {
        int[] n = new int[1];
        server.runOnServer(s -> n[0] = s.overworld().getEntitiesOfClass(AbstractArrow.class, AREA, a -> true).size());
        return n[0];
    }

    private static void log(String what, boolean ok) {
        System.out.println("MLMC " + (ok ? "ok " : "FAILED ") + what);
        if (!ok) throw new AssertionError(what);
    }
}
