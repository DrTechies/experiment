package petrock;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pet Rock: Story. Chapter 1, "Late Sunrise", played in its own empty dimension so your world is left alone. */
public final class Story {
    private enum Goal { REACH, HOLD, JUMP, ROCK_AT, COLLECT, SIT }

    private record Step(String mission, Goal goal, double x, double y, double z, double range, int count, double[][] spots, String[] after) {}

    private static Step step(String mission, Goal goal, double x, double y, double z, double range, int count, String... after) {
        return new Step(mission, goal, x, y, z, range, count, null, after);
    }

    private static Step collect(String mission, double[][] spots, String... after) {
        return new Step(mission, Goal.COLLECT, 0, 0, 0, 1.6, spots.length, spots, after);
    }

    private static final String[] INTRO = {
        "Every morning for four billion years, the sun came up on time.",
        "This morning it was late.",
        "Only one of us noticed."};

    private static final Step[] STEPS = {
        step("Find the rock under the old tree", Goal.REACH, 0.5, 200, 14.5, 3, 0,
                "Rocky: You are late too. Everyone is late today.", "Rocky: Yes, I talk. You never asked me anything."),
        step("Pick him up (empty hand, right-click)", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: You picked me up. Nobody asks a rock first.", "Rocky: ...It was nice anyway."),
        step("Jump 3 times to shake the sleep out of his eyes", Goal.JUMP, 0, 0, 0, 0, 3,
                "Rocky: Stop. I can see yesterday.", "Rocky: Take me to the camp. I do not walk. Things come to me. Mostly rain."),
        step("Carry Rocky to the camp", Goal.REACH, 12.5, 200, 0.5, 3, 0,
                "Rocky: The fire is dead. Somebody should fix that. Somebody with arms."),
        step("Put him down by the fire pit (tap right-click)", Goal.ROCK_AT, 12.5, 200, 0.5, 4, 0,
                "Rocky: Sticks. Dry ones. I will supervise."),
        collect("Gather 5 dry sticks (look for the sparkles)", new double[][] {{-10, -6}, {-14, 8}, {6, -14}, {18, 10}, {-4, 22}},
                "Rocky: Five. I counted to five once before. It took a winter."),
        step("Bring the sticks back to the fire pit", Goal.REACH, 12.5, 200, 0.5, 3, 0,
                "Rocky: Warm. I remember warm. I was inside something warm once.", "Rocky: We will not discuss the dinosaur.", "Rocky: Rain is coming. I can smell it. I have no nose."),
        step("Get Rocky under the shelter before he gets soggy", Goal.ROCK_AT, -12.5, 200, -10.5, 2.5, 0,
                "Rocky: Dry. You are better than the last person.", "Rocky: The last person was a crab."),
        step("Pick him up. He wants a view", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: Higher. The sun and I need to talk."),
        step("Climb the hill with Rocky", Goal.REACH, 0.5, 207, -24.5, 3.5, 0,
                "Rocky: There. Across the gap. The old stone eye.", "Rocky: Throw me at it.", "Rocky: I am sure. I have been thrown by glaciers."),
        step("Throw Rocky onto the glowing pillar (hold right-click 1s, then let go)", Goal.ROCK_AT, 0.5, 207, -36.5, 4, 0,
                "Rocky: WHEEE.", "Rocky: I will not admit I said that.", "The old stone eye opens. A bridge remembers itself."),
        step("Cross the bridge and pick him up", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: I carved things here, before I forgot them. Find them."),
        collect("Find the 3 old carvings (follow the sparkles)", new double[][] {{-6, -42}, {7, -42}, {0, -47}},
                "Rocky: A circle with lines. That is the sun. Smiling.", "Rocky: A small lump next to it. That is me. Handsome.", "Rocky: Under us, one word: STAY."),
        step("Set Rocky on the sunrise stone", Goal.ROCK_AT, 0.5, 207, -45.5, 2.5, 0,
                "Rocky: Sit with me. This part is quiet."),
        step("Sit with him (hold sneak)", Goal.SIT, 0.5, 207, -45.5, 5, 200),
    };

    private static final String[] ENDING = {
        "Rocky: There it is. Slow. Like it is carrying something.",
        "Rocky: It is tired. It has been getting up for a very long time.",
        "Rocky: A long time ago I promised it something. I do not remember what.",
        "Rocky: I know I could not do it alone. I do not have arms.",
        "Rocky: You can say no. Nobody asks a rock first. I am asking you.",
        "End of Chapter 1: Late Sunrise.  Chapter 2, The River, comes next."};

    private static final double[][] CAMERA_INTRO = {
        {34, 222, 34, 0, 200, 0}, {-30, 214, 20, 0, 201, 8}, {3, 202.2, 9, 0.5, 201, 14.5}};
    private static final double[][] CAMERA_END = {
        {6, 210, -41, 0.5, 208, -45.5}, {-8, 211, -50, 0.5, 208, -45}, {-6, 210, -45.5, 60, 222, -45.5}};

    public static AttachmentType<Integer> PROGRESS;

    private static ServerPlayer player;
    private static String back;
    private static long savedTime;
    private static int index, progress, ticks, loading, cinema, say, outro, missed;
    private static double[][] camera;
    private static boolean ending, wasOnGround;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    private static final Set<Integer> TAKEN = new HashSet<>();
    private static String line = "";

    public static boolean in(Level level) { return level.dimension().identifier().equals(PetRock.id("story")); }

    public static int step() { return index; }
    public static boolean running() { return player != null; }
    public static boolean busy() { return loading > 0 || cinema > 0; }

    static void init() {
        PROGRESS = AttachmentRegistry.create(PetRock.id("story_step"), b -> b.persistent(Codec.INT).copyOnDeath());
        PayloadTypeRegistry.clientboundPlay().register(Hud.TYPE, Hud.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Loading.TYPE, Loading.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(Commands.literal("rockstory")
                .then(Commands.literal("start").executes(c -> start(c.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("continue").executes(c -> start(c.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("stop").executes(c -> stop()))
                .then(Commands.literal("skip").executes(c -> skip()))
                .then(Commands.literal("loading").then(Commands.argument("which", IntegerArgumentType.integer(1, 4)).executes(c -> {
                    ServerPlayNetworking.send(c.getSource().getPlayerOrException(), new Loading(IntegerArgumentType.getInteger(c, "which")));
                    return 1;
                })))));
        ServerTickEvents.END_SERVER_TICK.register(Story::tick);
    }

    private static void run(String command) {
        MinecraftServer server = player.level().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void there(String command) { run("execute in petrock:story run " + command); }

    private static String name() { return player.getScoreboardName(); }

    private static int start(ServerPlayer who, boolean resume) {
        if (player != null) return 0;
        player = who;
        back = String.format(Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f %.1f %.1f", who.level().dimension().identifier(), name(),
                who.getX(), who.getY(), who.getZ(), who.getYRot(), who.getXRot());
        savedTime = Math.floorMod(who.level().getServer().overworld().getDefaultClockTime(), 24000L);
        int saved = resume ? who.getAttachedOrElse(PROGRESS, 0) : 0;
        index = saved < STEPS.length ? saved : 0;
        progress = 0;
        ticks = 0;
        ending = false;
        LINES.clear();
        TAKEN.clear();
        line = "";
        say = 0;
        loading = Loading.TICKS + 60;
        outro = 0;
        who.setGameMode(GameType.SPECTATOR);
        there("forceload add -48 -64 47 47");
        there("tp " + name() + " 0.5 230 0.5");
        return 1;
    }

    private static int stop() {
        if (player == null) return 0;
        ServerPlayNetworking.send(player, new Hud("", "", false));
        run(back);
        player.setGameMode(GameType.SURVIVAL);
        run("clear " + name() + " petrock:rock");
        run("time set " + savedTime);
        run("weather clear");
        there("forceload remove all");
        player = null;
        return 1;
    }

    /** for anyone who gets stuck */
    private static int skip() {
        if (player == null) return 0;
        if (cinema > 0) cinema = 1;
        else if (loading == 0) complete();
        return 1;
    }

    // ---------------- the map ----------------

    private static void build() {
        there("fill -30 198 -20 30 198 30 minecraft:dirt");
        there("fill -30 199 -20 30 199 30 minecraft:grass_block");
        there("fill -44 197 -20 -31 197 30 minecraft:water");
        // the old tree
        there("fill 0 200 17 0 205 17 minecraft:oak_log");
        there("fill -3 204 14 3 206 20 minecraft:oak_leaves[persistent=true] keep");
        there("setblock -2 200 16 minecraft:poppy");
        there("setblock 3 200 13 minecraft:dandelion");
        // camp
        there("setblock 12 200 2 minecraft:campfire[lit=false]");
        there("setblock 14 200 0 minecraft:oak_log[axis=z]");
        there("setblock 10 200 0 minecraft:oak_log[axis=z]");
        // shelter
        for (String post : new String[] {"-15 -13", "-10 -13", "-15 -8", "-10 -8"}) {
            String[] p = post.split(" ");
            there("fill " + p[0] + " 200 " + p[1] + " " + p[0] + " 202 " + p[1] + " minecraft:spruce_fence");
        }
        there("fill -16 203 -14 -9 203 -7 minecraft:spruce_slab");
        there("setblock -10 200 -12 minecraft:lantern");
        // the hill, climbed by steps from the north side of the camp
        for (int i = 0; i < 7; i++) there("fill -4 " + (200 + i) + " " + (-16 - i) + " 4 " + (200 + i) + " " + (-16 - i) + " minecraft:cobblestone_stairs[facing=north]");
        for (int i = 1; i < 7; i++) there("fill -4 200 " + (-16 - i) + " 4 " + (199 + i) + " " + (-16 - i) + " minecraft:stone");
        there("fill -4 200 -28 4 206 -23 minecraft:stone");
        there("fill -4 206 -28 4 206 -23 minecraft:grass_block");
        // the pillar and the far island
        there("fill -1 200 -37 1 206 -36 minecraft:stone_bricks");
        there("setblock 0 206 -36 minecraft:sea_lantern");
        there("fill -9 206 -50 9 206 -38 minecraft:grass_block");
        there("fill -7 204 -48 7 205 -40 minecraft:stone");
        there("setblock -6 207 -42 minecraft:chiseled_stone_bricks");
        there("setblock 7 207 -42 minecraft:chiseled_stone_bricks");
        there("setblock 0 207 -47 minecraft:chiseled_stone_bricks");
        there("setblock 0 206 -45 minecraft:smooth_stone");
        for (String f : new String[] {"-3 -40", "4 -48", "-8 -46", "8 -39"}) there("setblock " + f.replace(" ", " 207 ") + " minecraft:oxeye_daisy");
    }

    private static void bridge() {
        there("fill -1 206 -35 1 206 -29 minecraft:mossy_cobblestone");
        there("fill -1 206 -38 1 206 -37 minecraft:mossy_cobblestone");
    }

    private static void arrive() {
        there("kill @e[type=petrock:rock]");
        build();
        if (index > 10) bridge();
        run("clear " + name() + " petrock:rock");
        run("weather clear");
        run("time set " + 23300);
        there("summon petrock:rock 0.5 200 14.5 {Rotation:[180f,0f]}");
        if (index == 0) {
            film(CAMERA_INTRO, 300);
            speak(INTRO);
        } else {
            there("tp " + name() + " 12.5 200 -3.5 0 10");
            there("tp @e[type=petrock:rock] 12.5 200 0.5 180 0");
            player.setGameMode(GameType.ADVENTURE);
        }
    }

    // ---------------- running it ----------------

    private static void speak(String... lines) {
        for (String s : lines) LINES.add(s);
    }

    private static void film(double[][] path, int length) {
        camera = path;
        cinema = length;
        ticks = 0;
        player.setGameMode(GameType.SPECTATOR);
    }

    private static void shoot() {
        int length = ending ? 520 : 300;
        double t = Math.min(0.999, 1.0 - (double) cinema / length) * (camera.length - 1);
        int a = (int) t;
        double f = t - a;
        f = f * f * (3 - 2 * f);
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = camera[a][i] + (camera[a + 1][i] - camera[a][i]) * f;
        there(String.format(Locale.ROOT, "tp %s %.3f %.3f %.3f facing %.3f %.3f %.3f", name(), v[0], v[1] - 1.62, v[2], v[3], v[4], v[5]));
    }

    private static Rock rock() {
        if (!(player.level() instanceof ServerLevel level)) return null;
        List<Rock> rocks = level.getEntitiesOfClass(Rock.class, new AABB(-60, 150, -80, 60, 260, 60));
        return rocks.isEmpty() ? null : rocks.get(0);
    }

    private static boolean holding() {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i).is(PetRock.ROCK_ITEM)) return true;
        return false;
    }

    private static void tick(MinecraftServer server) {
        if (player == null) return;
        if (player.hasDisconnected()) { player = null; return; }
        // respawning makes a new player object
        ServerPlayer current = server.getPlayerList().getPlayer(player.getUUID());
        if (current != null) player = current;
        ticks++;
        if (loading > 0) {
            loading--;
            if (loading == Loading.TICKS) ServerPlayNetworking.send(player, new Loading(1));
            if (loading == Loading.TICKS - 60) arrive();
            if (loading > 0) return;
            ticks = 0;
        }
        if (say > 0) say--;
        if (say == 0) {
            line = LINES.isEmpty() ? "" : LINES.poll();
            say = line.isEmpty() ? 0 : Math.max(60, line.length() * 2);
            if (line.startsWith("Rocky")) player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.VOICE, 0.6f, 0.7f);
        }
        if (cinema > 0) {
            shoot();
            if (ending && cinema == 420) run("time set 23600");
            if (ending && cinema == 220) run("time set 500");
            if (--cinema == 0) endOfCinema();
        } else if (index < STEPS.length) {
            play(STEPS[index]);
        } else if (ending && --outro <= 0) {
            stop();
            return;
        }
        String mission = "";
        if (cinema == 0 && index < STEPS.length) {
            Step s = STEPS[index];
            mission = s.mission + (s.goal == Goal.COLLECT || s.goal == Goal.JUMP ? "  " + progress + "/" + s.count : "");
        }
        if (ticks % 5 == 0) ServerPlayNetworking.send(player, new Hud(mission, line, cinema > 0));
    }

    private static void endOfCinema() {
        if (ending) {
            ServerPlayNetworking.send(player, new Loading(2));
            outro = Loading.TICKS + 20;
            return;
        }
        there("tp " + name() + " 0.5 200 2.5 0 10");
        player.setGameMode(GameType.ADVENTURE);
    }

    private static void play(Step s) {
        ServerLevel level = (ServerLevel) player.level();
        if (!Story.in(level)) { there("tp " + name() + " 12.5 200 -3.5 0 10"); return; }
        Rock rock = rock();
        // nothing is ever lost over the edge
        if (player.getY() < 190) there("tp " + name() + (index >= 11 ? " 0.5 207 -25.5" : " 12.5 200 -3.5"));
        if (rock != null && rock.getY() < 196) there("tp @e[type=petrock:rock] " + (index == 10 ? "0.5 207 -25.5" : "12.5 200 0.5"));
        if (rock == null && !holding() && ticks % 40 == 0) there(String.format(Locale.ROOT, "summon petrock:rock %.2f %.2f %.2f", player.getX(), player.getY(), player.getZ() + 1));

        boolean done = false;
        // a bad throw comes back, so he can never be stranded out of reach
        if (index == 10 && rock != null && !holding() && rock.onGround() && rock.getZ() < -30 && rock.position().distanceTo(new Vec3(s.x, s.y, s.z)) >= s.range) {
            if (++missed > 50) {
                there("tp @e[type=petrock:rock] 0.5 207 -25.5");
                speak("Rocky: Missed. Again. I have time.");
                missed = 0;
            }
        } else missed = 0;
        Vec3 at = new Vec3(s.x, s.y, s.z);
        switch (s.goal) {
            case REACH -> {
                sparkle(level, s.x, s.y + 0.2, s.z);
                done = player.position().distanceTo(at) < s.range;
            }
            case HOLD -> {
                if (rock != null) sparkle(level, rock.getX(), rock.getY() + 1, rock.getZ());
                done = holding();
            }
            case JUMP -> {
                if (wasOnGround && !player.onGround() && holding()) progress++;
                wasOnGround = player.onGround();
                done = progress >= s.count;
            }
            case ROCK_AT -> {
                sparkle(level, s.x, s.y + 0.3, s.z);
                done = rock != null && !holding() && rock.position().distanceTo(at) < s.range && rock.onGround();
            }
            case COLLECT -> {
                double y = index == 5 ? 200 : 207;
                for (int i = 0; i < s.spots.length; i++) {
                    if (TAKEN.contains(i)) continue;
                    double x = s.spots[i][0] + 0.5, z = s.spots[i][1] + 0.5;
                    sparkle(level, x, y + 0.5, z);
                    if (player.position().distanceTo(new Vec3(x, y, z)) < s.range) {
                        TAKEN.add(i);
                        progress++;
                        level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1, 1 + progress * 0.1f);
                    }
                }
                done = progress >= s.count;
            }
            case SIT -> {
                if (player.isShiftKeyDown() && player.position().distanceTo(at) < s.range) progress++;
                done = progress >= s.count;
            }
        }
        if (done) complete();
    }

    private static void sparkle(ServerLevel level, double x, double y, double z) {
        if (ticks % 5 == 0) level.sendParticles(ParticleTypes.END_ROD, x, y, z, 2, 0.15, 0.4, 0.15, 0.01);
    }

    private static void complete() {
        if (index >= STEPS.length) return;
        Step s = STEPS[index];
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
        speak(s.after);
        if (index == 6) { there("setblock 12 200 2 minecraft:campfire[lit=true]"); run("weather rain"); }
        if (index == 7) run("weather clear");
        if (index == 10) bridge();
        index++;
        progress = 0;
        TAKEN.clear();
        player.setAttached(PROGRESS, index);
        if (index == STEPS.length) {
            ending = true;
            LINES.clear();
            say = 0;
            film(CAMERA_END, 520);
            speak(ENDING);
        }
    }
}
