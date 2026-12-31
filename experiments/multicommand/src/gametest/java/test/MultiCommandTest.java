package test;

import com.mojang.blaze3d.platform.InputConstants;
import multicommand.MultiCommand;
import net.minecraft.client.input.KeyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;
import net.minecraft.core.registries.BuiltInRegistries;

/** Starts the real game, pastes multi-line commands, runs the mansion file and checks every block. */
public class MultiCommandTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("mlmc");
        try (InputStream in = getClass().getResourceAsStream("/mansion.mlmc")) {
            Files.createDirectories(folder);
            Files.copy(in, folder.resolve("mansion.mlmc"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("tp @a 8 8 8 180 0");
            context.waitTicks(100);
            server.runCommand("fill -56 7 -56 71 7 71 minecraft:stone");
            server.runCommand("tp @a 8 8 8 180 0"); // back up: the player fell before the floor existed
            context.waitTicks(20);

            // multi-line paste
            openChat(context);
            context.runOnClient(mc -> mc.keyboardHandler.setClipboard("/setblock 30 9 30 minecraft:gold_block\r\n/setblock 31 9 30 minecraft:diamond_block\n"));
            // the simulated keyboard does not carry Ctrl, so hand the chat box a real Ctrl+V event
            context.runOnClient(mc -> {
                MultiCommand.chatBox.keyPressed(new KeyEvent(InputConstants.KEY_V, 'v', InputConstants.MOD_CONTROL));
                System.out.println("MLMC box: " + MultiCommand.chatBox.getValue());
            });
            context.waitTicks(5);
            context.takeScreenshot("1-pasted");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(40);
            expect(server, 30, 9, 30, "gold_block");
            expect(server, 31, 9, 30, "diamond_block");

            openChat(context);
            context.getInput().typeChars("/mlmc mansion");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(15);
            server.runCommand("tp @a 30 30 30"); // the build must not follow the player
            context.waitTicks(600);

            String expected;
            try (InputStream in = getClass().getResourceAsStream("/expected.tsv")) {
                expected = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            server.runOnServer(s -> {
                int wrong = 0, total = 0;
                var kinds = new java.util.TreeMap<String, Integer>();
                var examples = new java.util.HashMap<String, BlockPos>();
                for (String line : expected.split("\n")) {
                    String[] p = line.split(" ");
                    BlockPos pos = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                    String actual = BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(pos).getBlock()).getPath();
                    total++;
                    // covered grass turning to dirt is normal game behaviour
                    if (actual.equals(p[3]) || (p[3].equals("grass_block") && actual.equals("dirt"))) continue;
                    wrong++;
                    kinds.merge(p[3] + ">" + actual, 1, Integer::sum);
                    examples.putIfAbsent(p[3] + ">" + actual, pos);
                }
                kinds.forEach((k, n) -> System.out.println("MLMC diff " + k + " x" + n + " e.g. " + examples.get(k).toShortString()));
                System.out.println("MLMC RESULT " + wrong + " mismatches of " + total);
                if (wrong > 0) throw new AssertionError("mansion differs from the simulator: " + wrong);
            });

            // no spot anywhere on the build may be dark enough for a mob to spawn
            server.runOnServer(s -> {
                var level = s.overworld();
                int dark = 0;
                for (int x = -39; x <= 55; x++)
                    for (int y = 9; y <= 53; y++)
                        for (int z = -53; z <= 7; z++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            if (level.getBrightness(LightLayer.BLOCK, pos) != 0) continue;
                            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
                            boolean room = true;
                            for (BlockPos p : new BlockPos[] {pos, pos.above()})
                                room &= level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty();
                            if (room && dark++ < 25) System.out.println("MLMC dark " + pos.toShortString());
                        }
                System.out.println("MLMC DARK SPOTS " + dark);
            });

            server.runCommand("gamemode spectator @a");
            server.runCommand("gamerule sendCommandFeedback false");
            shot(context, server, "2-mansion", "48 52 36 facing 8 24 -24");
            shot(context, server, "3-hall", "8 23 -10.5 facing 8 21 -30");
            shot(context, server, "4-library", "-0.5 23 -24 facing -8 19 -33");
            shot(context, server, "5-living-room", "-0.5 23 -12 facing -10 19 -18");
            shot(context, server, "6-dining", "15.5 23 -24 facing 21 19 -31");
            shot(context, server, "7-kitchen", "15.5 23 -12 facing 25 19 -18");
            shot(context, server, "8-bedroom", "-0.5 30 -23.5 facing -7 27 -33");
            shot(context, server, "9-bathroom", "-0.5 30 -12 facing -9 26 -16");
        }
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, String where) {
        server.runCommand("tp @a " + where);
        context.waitTicks(60);
        context.takeScreenshot(name);
    }

    private static void openChat(ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyChat);
        context.waitTicks(5);
    }

    private static void expect(TestServerContext server, int x, int y, int z, String id) {
        server.runOnServer(s -> {
            String actual = BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(new BlockPos(x, y, z)).getBlock()).getPath();
            if (!actual.equals(id)) throw new AssertionError("paste: want " + id + " got " + actual);
            System.out.println("MLMC paste ok " + id);
        });
    }
}
