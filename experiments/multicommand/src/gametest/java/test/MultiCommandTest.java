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
            context.waitTicks(200);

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

            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 45 45 35 facing 8 24 -22");
            context.waitTicks(100);
            context.takeScreenshot("2-mansion");
            server.runCommand("tp @a 4.5 31 -24 facing -4 27 -34");
            context.waitTicks(60);
            context.takeScreenshot("3-bedroom");
        }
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
