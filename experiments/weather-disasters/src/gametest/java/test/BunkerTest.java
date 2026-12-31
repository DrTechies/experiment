package test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import weatherdisasters.Shelter;
import weatherdisasters.Storms;

/** Builds Bunker.mlmc in the real game, works the door with its lever and throws every disaster at it. */
public class BunkerTest implements FabricClientGameTest {
    // the player stands at 0 100 0
    private static final BlockPos DOOR_LEVER = new BlockPos(-2, 100, -6);
    private static final BlockPos LIGHT_LEVER = new BlockPos(0, 100, -14);
    private static final BlockPos INSIDE = new BlockPos(0, 101, -10);

    @Override
    public void runTest(ClientGameTestContext context) {
        String file;
        try (InputStream in = getClass().getResourceAsStream("/Bunker.mlmc")) {
            file = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            TestServerContext server = game.getServer();
            context.waitTicks(40);
            server.runCommand("gamemode creative @a");
            server.runCommand("time set noon");
            server.runCommand("disaster false natural");
            server.runCommand("gamerule send_command_feedback false");
            server.runCommand("tp @a 0 100 0 180 10");
            server.runCommand("fill -30 99 -40 30 99 15 minecraft:grass_block");
            server.runCommand("tp @a 0 100 0 180 10");
            context.waitTicks(60);
            for (String line : file.split("\n")) {
                int at = line.indexOf(" run ");
                if (line.startsWith("/execute") && at > 0) server.runCommand("execute positioned 0 100 0 run " + line.substring(at + 5));
            }
            context.waitTicks(60);

            check(server, "door starts open", l -> l.getBlockState(new BlockPos(0, 100, -4)).isAir() && l.getBlockState(new BlockPos(0, 101, -4)).isAir());
            check(server, "open door is not sealed", l -> !Shelter.sealed(l, INSIDE));
            check(server, "chests stocked", l -> l.getBlockEntity(new BlockPos(-2, 100, -14)) instanceof net.minecraft.world.Container a && a.getItem(26).getCount() == 64
                    && l.getBlockEntity(new BlockPos(2, 101, -14)) instanceof net.minecraft.world.Container b && !b.getItem(26).isEmpty());
            check(server, "side lamps lit", l -> lit(l, new BlockPos(-6, 102, -10)) && lit(l, new BlockPos(6, 102, -7)));
            check(server, "switch lamps off", l -> !lit(l, new BlockPos(0, 101, -15)));
            context.takeScreenshot("b1-outside-open");

            pull(server, LIGHT_LEVER);
            context.waitTicks(10);
            check(server, "light lever turns lamps on", l -> lit(l, new BlockPos(0, 101, -15)) && lit(l, new BlockPos(-1, 100, -15)) && lit(l, new BlockPos(1, 100, -15)));

            pull(server, DOOR_LEVER);
            context.waitTicks(20);
            server.runOnServer(s -> {
                for (BlockPos p : new BlockPos[] {DOOR_LEVER, DOOR_LEVER.above(), new BlockPos(-2,100,-4), new BlockPos(-1,100,-4), new BlockPos(0,100,-4),
                        new BlockPos(-2,101,-4), new BlockPos(-1,101,-4), new BlockPos(0,101,-4)})
                    System.out.println("MLMC state " + p.toShortString() + " " + s.overworld().getBlockState(p));
            });
            check(server, "lever closes the door", l -> !l.getBlockState(new BlockPos(0, 100, -4)).isAir() && !l.getBlockState(new BlockPos(0, 101, -4)).isAir());
            check(server, "closed door seals the bunker", l -> Shelter.sealed(l, INSIDE));
            pull(server, DOOR_LEVER);
            context.waitTicks(20);
            check(server, "lever opens the door again", l -> l.getBlockState(new BlockPos(0, 100, -4)).isAir() && l.getBlockState(new BlockPos(0, 101, -4)).isAir());
            pull(server, DOOR_LEVER);
            context.waitTicks(20);
            context.takeScreenshot("b2-outside-closed");

            HashMap<BlockPos, BlockState> before = new HashMap<>();
            server.runOnServer(s -> {
                for (BlockPos p : BlockPos.betweenClosed(-9, 97, -18, 9, 108, -2)) before.put(p.immutable(), s.overworld().getBlockState(p));
            });
            server.runCommand("tp @a 0 100 -10 180 0");
            server.runCommand("gamemode survival @a");
            server.runCommand("execute positioned 0 100 0 run disaster true flood");
            server.runCommand("disaster true tornado");
            server.runCommand("disaster true earthquake");
            server.runCommand("disaster true hail");
            server.runCommand("disaster true lightning");
            for (int i = 0; i < 40; i++) {   // hold the tornado on top of the bunker
                server.runOnServer(s -> Storms.tornado = new net.minecraft.world.phys.Vec3(0, 107, -10));
                context.waitTicks(20);
            }
            context.takeScreenshot("b3-inside-during-storm");
            check(server, "flood is over the door", l -> Storms.floodY > 102);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                log("player unhurt and still inside: health " + player.getHealth() + " at " + player.blockPosition().toShortString(),
                        player.getHealth() >= 20 && player.getZ() < -5 && player.getZ() > -15 && Math.abs(player.getX()) < 6);
                int changed = 0;
                for (var entry : before.entrySet()) {
                    BlockState now = s.overworld().getBlockState(entry.getKey());
                    // grass under and around the bunker may turn to dirt or burn; only the bunker itself counts
                    if (now.getBlock() != entry.getValue().getBlock() && entry.getKey().getY() >= 100) {
                        if (changed++ < 10) System.out.println("MLMC changed " + entry.getKey().toShortString() + " "
                                + BuiltInRegistries.BLOCK.getKey(entry.getValue().getBlock()).getPath() + " -> " + BuiltInRegistries.BLOCK.getKey(now.getBlock()).getPath());
                    }
                }
                log("bunker blocks changed: " + changed, changed == 0);
            });
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 16 112 8 facing 0 101 -10");
            context.waitTicks(40);
            context.takeScreenshot("b4-storm-outside");
            server.runCommand("disaster false all");
        }
    }

    private interface Check { boolean test(ServerLevel level); }

    private static void check(TestServerContext server, String what, Check check) {
        server.runOnServer(s -> log(what, check.test(s.overworld())));
    }

    private static boolean lit(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).toString().contains("redstone_lamp}[lit=true]");
    }

    private static void pull(TestServerContext server, BlockPos pos) {
        server.runOnServer(s -> {
            BlockState state = s.overworld().getBlockState(pos);
            ((LeverBlock) state.getBlock()).pull(state, s.overworld(), pos, null);
        });
    }

    private static void log(String what, boolean ok) {
        System.out.println("MLMC " + (ok ? "ok " : "FAILED ") + what);
        if (!ok) throw new AssertionError(what);
    }
}
