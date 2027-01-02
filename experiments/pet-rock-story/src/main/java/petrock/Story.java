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
    enum Goal { REACH, HOLD, JUMP, ROCK_AT, COLLECT, SIT }

    record Step(String mission, Goal goal, double x, double y, double z, double range, int count, double[][] spots, boolean thrown, String[] after) {}

    static Step thrown(String mission, double x, double y, double z, double range, String... after) {
        return new Step(mission, Goal.ROCK_AT, x, y, z, range, 0, null, true, after);
    }

    static Step step(String mission, Goal goal, double x, double y, double z, double range, int count, String... after) {
        return new Step(mission, goal, x, y, z, range, count, null, false, after);
    }

    static Step collect(String mission, double[][] spots, String... after) {
        return new Step(mission, Goal.COLLECT, 0, 200, 0, 1.8, spots.length, spots, false, after);
    }

    private static final String[] INTRO = {
        "Every morning for four billion years, the sun came up on time.",
        "This morning it was late.",
        "Only one of us noticed."};

    private static final Step[] STEPS = {
        step("Find the rock under the old tree", Goal.REACH, 0.5, 200, 60.5, 3, 0,
                "Rocky: You are late too. Everyone is late today.", "Rocky: Yes, I talk. You never asked me anything."),
        step("Pick him up (empty hand, right-click)", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: You picked me up. Nobody asks a rock first.", "Rocky: ...It was nice anyway."),
        step("Jump 3 times to shake the sleep out of his eyes", Goal.JUMP, 0, 0, 0, 0, 3,
                "Rocky: Stop. I can see yesterday.", "Rocky: Take me to the camp. I do not walk. Things come to me. Mostly rain."),
        step("Carry Rocky to the camp", Goal.REACH, 60.5, 200, 0.5, 3, 0,
                "Rocky: The fire is dead. Somebody should fix that. Somebody with arms."),
        step("Put him down by the fire pit (tap right-click)", Goal.ROCK_AT, 60.5, 200, 0.5, 4, 0,
                "Rocky: Sticks. Dry ones. I will supervise."),
        collect("Gather 5 dry sticks (look for the sparkles)", new double[][] {{-45, -6}, {-62, 40}, {28, -35}, {80, 45}, {-20, 85}},
                "Rocky: Five. I counted to five once before. It took a winter."),
        step("Bring the sticks back to the fire pit", Goal.REACH, 60.5, 200, 0.5, 3, 0,
                "Rocky: Warm. I remember warm. I was inside something warm once.", "Rocky: We will not discuss the dinosaur.", "Rocky: Rain is coming. I can smell it. I have no nose."),
        step("Get Rocky under the shelter before he gets soggy", Goal.ROCK_AT, -60.5, 200, -30.5, 2.5, 0,
                "Rocky: Dry. You are better than the last person.", "Rocky: The last person was a crab."),
        step("Pick him up. He wants a view", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: Higher. The sun and I need to talk."),
        step("Climb the hill with Rocky", Goal.REACH, 0.5, 207, -84.5, 3.5, 0,
                "Rocky: There. Across the gap. The old stone eye.", "Rocky: Throw me at it.", "Rocky: I am sure. I have been thrown by glaciers."),
        thrown("Throw Rocky onto the glowing pillar (hold right-click 1s, then let go)", 0.5, 207, -96.5, 4,
                "Rocky: WHEEE.", "Rocky: I will not admit I said that.", "The old stone eye opens. A bridge remembers itself."),
        step("Cross the bridge and pick him up", Goal.HOLD, 0, 0, 0, 0, 0,
                "Rocky: I carved things here, before I forgot them. Find them."),
        collect("Find the 3 old carvings (follow the sparkles)", new double[][] {{-6, -102}, {7, -102}, {0, -107}},
                "Rocky: A circle with lines. That is the sun. Smiling.", "Rocky: A small lump next to it. That is me. Handsome.", "Rocky: Under us, one word: STAY."),
        step("Set Rocky on the sunrise stone", Goal.ROCK_AT, 0.5, 207, -105.5, 2.5, 0,
                "Rocky: Sit with me. This part is quiet."),
        step("Sit with him (hold sneak)", Goal.SIT, 0.5, 207, -105.5, 5, 200),
    };

    private static final String[] ENDING = {
        "Rocky: There it is. Slow. Like it is carrying something.",
        "Rocky: It is tired. It has been getting up for a very long time.",
        "Rocky: A long time ago I promised it something. I do not remember what.",
        "Rocky: I know I could not do it alone. I do not have arms.",
        "Rocky: You can say no. Nobody asks a rock first. I am asking you.",
        "End of Chapter 1: Late Sunrise."};

    private static final double[][] CAMERA_INTRO = {
        {80, 245, 110, 0, 200, 0}, {-60, 222, 70, 0, 201, 30}, {3, 202.2, 55, 0.5, 201, 60.5}};
    private static final double[][] CAMERA_END = {
        {6, 210, -101, 0.5, 208, -105.5}, {-8, 211, -110, 0.5, 208, -105}, {-6, 210, -105.5, 60, 222, -105.5}};

    public static AttachmentType<Integer> PROGRESS;

    private static ServerPlayer player;
    private static int chapter = 1;
    private static Vec3 safe = new Vec3(0.5, 200, 36.5);
    private static String back;
    private static long savedTime;
    private static int loadingScreen = 1, index, progress, ticks, loading, cinema, say, outro, missed;
    private static double[][] camera;
    private static boolean ending, wasOnGround;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    private static final Set<Integer> TAKEN = new HashSet<>();
    private static String line = "";

    private static Step[] steps() { return chapter == 2 ? River.STEPS : STEPS; }
    /** which Rocky this chapter has */
    public static int look() { return chapter == 2 ? 1 : 0; }
    public static int chapter() { return chapter; }

    public static boolean in(Level level) { return level.dimension().identifier().equals(PetRock.id("story")); }

    public static int step() { return index; }
    public static boolean running() { return player != null; }
    public static boolean busy() { return loading > 0 || cinema > 0; }

    static void init() {
        PROGRESS = AttachmentRegistry.create(PetRock.id("story_step"), b -> b.persistent(Codec.INT).copyOnDeath());
        PayloadTypeRegistry.clientboundPlay().register(Hud.TYPE, Hud.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Loading.TYPE, Loading.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(Commands.literal("rockstory")
                .then(Commands.literal("start").executes(c -> start(c.getSource().getPlayerOrException(), 1, 0))
                        .then(Commands.argument("chapter", IntegerArgumentType.integer(1, 2)).executes(c ->
                                start(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "chapter"), 0))))
                .then(Commands.literal("continue").executes(c -> {
                    int saved = c.getSource().getPlayerOrException().getAttachedOrElse(PROGRESS, 0);
                    return start(c.getSource().getPlayerOrException(), saved >= 200 ? 2 : 1, saved % 100);
                }))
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

    static void there(String command) { run("execute in petrock:story run " + command); }

    private static String name() { return player.getScoreboardName(); }

    private static int start(ServerPlayer who, int which, int from) {
        if (player != null) return 0;
        player = who;
        back = String.format(Locale.ROOT, "execute in %s run tp %s %.2f %.2f %.2f %.1f %.1f", who.level().dimension().identifier(), name(),
                who.getX(), who.getY(), who.getZ(), who.getYRot(), who.getXRot());
        savedTime = Math.floorMod(who.level().getServer().overworld().getDefaultClockTime(), 24000L);
        begin(which, from, which == 2 ? 2 : 1);
        return 1;
    }

    /** load a chapter: go there, show Rocky being silly, build the map */
    private static void begin(int which, int from, int screen) {
        chapter = which;
        index = from < steps().length ? from : 0;
        loadingScreen = screen;
        progress = 0;
        ticks = 0;
        cinema = 0;
        ending = false;
        LINES.clear();
        TAKEN.clear();
        line = "";
        say = 0;
        loading = Loading.TICKS + 60;
        outro = 0;
        player.setGameMode(GameType.SPECTATOR);
        int x = chapter == 2 ? River.X : 0;
        there("forceload remove all");
        there("forceload add " + (x - 112) + " -128 " + (x + 111) + " 111");
        there("tp " + name() + " " + x + ".5 230 0.5");
    }

    private static int stop() {
        if (player == null) return 0;
        ServerPlayNetworking.send(player, new Hud("", "", false, 0));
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

    static void fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        there("fill " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2 + " " + block);
    }

    static void set(int x, int y, int z, String block) { there("setblock " + x + " " + y + " " + z + " " + block); }

    /** places the missions need, which the scenery keeps away from */
    private static final int[][] KEEP = {{0, 60}, {0, 36}, {60, 0}, {-60, -30}, {-45, -6}, {-62, 40}, {28, -35}, {80, 45}, {-20, 85}, {0, -70}};

    private static boolean clear(int x, int z, int room) {
        for (int[] k : KEEP) if (Math.abs(x - k[0]) <= room && Math.abs(z - k[1]) <= room) return false;
        return true;
    }

    private static void path(int x1, int z1, int x2, int z2) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        for (int i = 0; i <= steps; i += 2) {
            int x = x1 + (x2 - x1) * i / steps, z = z1 + (z2 - z1) * i / steps;
            fill(x - 1, 199, z - 1, x + 1, 199, z + 1, "minecraft:dirt_path");
        }
    }

    private static void build() {
        for (int x = -96; x <= 96; x += 48) for (int z = -76; z <= 110; z += 48) {
            fill(x, 198, z, Math.min(96, x + 47), 198, Math.min(110, z + 47), "minecraft:dirt");
            fill(x, 199, z, Math.min(96, x + 47), 199, Math.min(110, z + 47), "minecraft:grass_block");
        }
        fill(-110, 197, -76, -97, 197, 110, "minecraft:water");
        path(0, 36, 0, 60);
        path(0, 36, 60, 0);
        path(0, 36, -60, -30);
        path(0, 36, 0, -75);
        // a forest, boulders and flowers, the same every time
        java.util.Random random = new java.util.Random(4);
        for (int i = 0; i < 130; i++) {
            int x = random.nextInt(184) - 92, z = random.nextInt(178) - 72, h = 4 + random.nextInt(3);
            if (!clear(x, z, 8) || Math.abs(x) < 6) continue;
            String wood = random.nextInt(4) == 0 ? "birch" : random.nextInt(5) == 0 ? "cherry" : "oak";
            fill(x - 2, 199 + h, z - 2, x + 2, 200 + h, z + 2, "minecraft:" + wood + "_leaves[persistent=true]");
            fill(x - 1, 201 + h, z - 1, x + 1, 201 + h, z + 1, "minecraft:" + wood + "_leaves[persistent=true]");
            fill(x, 200, z, x, 199 + h, z, "minecraft:" + wood + "_log");
        }
        for (int i = 0; i < 25; i++) {
            int x = random.nextInt(180) - 90, z = random.nextInt(170) - 70;
            if (!clear(x, z, 9) || Math.abs(x) < 7) continue;
            fill(x, 200, z, x + 2, 200, z + 2, "minecraft:mossy_cobblestone");
            fill(x, 201, z, x + 1, 201, z + 1, "minecraft:stone");
        }
        String[] flowers = {"poppy", "dandelion", "cornflower", "oxeye_daisy", "allium", "short_grass", "short_grass", "short_grass"};
        for (int i = 0; i < 450; i++) {
            int x = random.nextInt(190) - 95, z = random.nextInt(184) - 75;
            set(x, 200, z, "minecraft:" + flowers[random.nextInt(flowers.length)] + " keep");
        }
        // mountains around the back, too tall to matter, there to be looked at
        for (int m = 0; m < 5; m++) {
            int x = -76 + m * 38, z = 100;
            for (int i = 0; i < 9 + m % 3 * 3; i++) {
                int w = 14 - i;
                if (w < 0) break;
                fill(x - w, 200 + i, z - w / 2, x + w, 200 + i, Math.min(110, z + w / 2), i > 7 ? "minecraft:snow_block" : "minecraft:stone");
            }
        }
        // the old tree, the biggest thing for miles
        fill(-4, 206, 59, 4, 209, 67, "minecraft:oak_leaves[persistent=true]");
        fill(-2, 210, 61, 2, 211, 65, "minecraft:oak_leaves[persistent=true]");
        fill(0, 200, 63, 1, 208, 64, "minecraft:oak_log");
        // camp
        set(60, 200, 2, "minecraft:campfire[lit=false]");
        set(62, 200, 0, "minecraft:oak_log[axis=z]");
        set(58, 200, 0, "minecraft:oak_log[axis=z]");
        fill(63, 200, 4, 66, 202, 7, "minecraft:white_wool hollow");
        fill(64, 200, 4, 65, 201, 4, "minecraft:air");
        // shelter
        for (int[] post : new int[][] {{-63, -33}, {-58, -33}, {-63, -28}, {-58, -28}}) fill(post[0], 200, post[1], post[0], 202, post[1], "minecraft:spruce_fence");
        fill(-64, 203, -34, -57, 203, -27, "minecraft:spruce_slab");
        set(-58, 200, -32, "minecraft:lantern");
        // lanterns along the way to the hill
        for (int z = 20; z >= -70; z -= 15) {
            set(3, 200, z, "minecraft:spruce_fence");
            set(3, 201, z, "minecraft:lantern");
        }
        // the hill
        for (int i = 0; i < 7; i++) fill(-4, 200 + i, -76 - i, 4, 200 + i, -76 - i, "minecraft:cobblestone_stairs[facing=north]");
        for (int i = 1; i < 7; i++) fill(-4, 200, -76 - i, 4, 199 + i, -76 - i, "minecraft:stone");
        fill(-9, 200, -88, 9, 206, -83, "minecraft:stone");
        fill(-9, 206, -88, 9, 206, -83, "minecraft:grass_block");
        // the pillar and the far island
        fill(-1, 200, -97, 1, 206, -96, "minecraft:stone_bricks");
        set(0, 206, -96, "minecraft:sea_lantern");
        fill(-14, 206, -118, 14, 206, -98, "minecraft:grass_block");
        fill(-11, 203, -115, 11, 205, -101, "minecraft:stone");
        set(-6, 207, -102, "minecraft:chiseled_stone_bricks");
        set(7, 207, -102, "minecraft:chiseled_stone_bricks");
        set(0, 207, -107, "minecraft:chiseled_stone_bricks");
        set(0, 206, -105, "minecraft:smooth_stone");
        for (int i = 0; i < 40; i++) set(random.nextInt(26) - 13, 207, -99 - random.nextInt(19), "minecraft:oxeye_daisy keep");
    }

    private static void bridge() {
        fill(-1, 206, -95, 1, 206, -89, "minecraft:mossy_cobblestone");
        fill(-1, 206, -98, 1, 206, -97, "minecraft:mossy_cobblestone");
    }

    private static void arrive() {
        there("kill @e[type=petrock:rock]");
        there("kill @e[type=minecraft:chicken]");
        if (chapter == 2) River.build(); else build();
        if (chapter == 1 && index > 10) bridge();
        run("clear " + name() + " petrock:rock");
        run("weather clear");
        run("time set " + 23300);
        int x = chapter == 2 ? River.X : 0;
        safe = new Vec3(x + 0.5, 200, 36.5);
        there("summon petrock:rock " + x + ".5 200 " + (chapter == 2 ? "30.5" : "60.5") + " {Rotation:[180f,0f]}");
        if (index == 0) {
            film(chapter == 2 ? River.CAMERA_INTRO : CAMERA_INTRO, 300);
            speak(chapter == 2 ? River.INTRO : INTRO);
        } else {
            safe = chapter == 2 ? new Vec3(x + 0.5, 200, 36.5) : new Vec3(60.5, 200, -3.5);
            there("tp " + name() + " " + safe.x + " 200 " + safe.z + " 0 10");
            there("tp @e[type=petrock:rock] " + safe.x + " 200 " + (safe.z + 3) + " 180 0");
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
        List<Rock> rocks = level.getEntitiesOfClass(Rock.class, player.getBoundingBox().inflate(300));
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
            if (loading == Loading.TICKS) ServerPlayNetworking.send(player, new Loading(loadingScreen));
            if (loading == Loading.TICKS - 60) arrive();
            if (loading > 0) return;
            ticks = 0;
        }
        if (say > 0) say--;
        if (say == 0) {
            line = LINES.isEmpty() ? "" : LINES.poll();
            say = line.isEmpty() ? 0 : Math.max(60, line.length() * 2);
            if (line.startsWith("Rocky") || line.startsWith("Heron")) player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.VOICE, 0.6f, 0.7f);
        }
        if (cinema > 0) {
            shoot();
            if (ending && cinema == 420) run("time set 23600");
            if (ending && cinema == 220) run("time set 500");
            if (--cinema == 0) endOfCinema();
        } else if (index < steps().length) {
            play(steps()[index]);
        } else if (ending && --outro <= 0) {
            stop();
            return;
        }
        String mission = "";
        if (cinema == 0 && index < steps().length) {
            Step s = steps()[index];
            mission = s.mission + (s.goal == Goal.COLLECT || s.goal == Goal.JUMP ? "  " + progress + "/" + s.count : "");
        }
        if (ticks % 5 == 0) ServerPlayNetworking.send(player, new Hud(mission, line, cinema > 0, look()));
    }

    private static void endOfCinema() {
        if (ending) {
            if (chapter == 1) {
                player.setAttached(PROGRESS, 200);
                begin(2, 0, 2);
            } else {
                ServerPlayNetworking.send(player, new Loading(3));
                outro = Loading.TICKS + 20;
            }
            return;
        }
        there("tp " + name() + " " + (chapter == 2 ? River.X : 0) + ".5 200 36.5 " + (chapter == 2 ? "180" : "0") + " 10");
        player.setGameMode(GameType.ADVENTURE);
    }

    private static void play(Step s) {
        ServerLevel level = (ServerLevel) player.level();
        if (!Story.in(level)) { there("tp " + name() + " " + safe.x + " " + safe.y + " " + safe.z); return; }
        Rock rock = rock();
        // nothing is ever lost over the edge
        if (player.onGround() && player.getY() >= 199) safe = player.position();
        if (player.getY() < 190) there("tp " + name() + " " + safe.x + " " + safe.y + " " + safe.z);
        if (rock != null && rock.getY() < 190) there("tp @e[type=petrock:rock] " + safe.x + " " + safe.y + " " + safe.z);
        if (rock == null && !holding() && ticks % 40 == 0) there(String.format(Locale.ROOT, "summon petrock:rock %.2f %.2f %.2f", safe.x, safe.y, safe.z));

        boolean done = false;
        // a bad throw comes back, so he can never be stranded out of reach
        if (s.thrown && rock != null && !holding() && (rock.onGround() || rock.isInWater()) && player.distanceTo(rock) > 5
                && rock.position().distanceTo(new Vec3(s.x, s.y, s.z)) >= s.range) {
            if (++missed > 60) {
                there("tp @e[type=petrock:rock] " + safe.x + " " + safe.y + " " + safe.z);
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
                done = rock != null && !holding() && rock.position().distanceTo(at) < s.range && (rock.onGround() || s.thrown && rock.isInWater() && rock.getZ() < at.z + 2);
            }
            case COLLECT -> {
                double y = chapter == 1 && index > 5 ? 207 : 200;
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
        if (index >= steps().length) return;
        Step s = steps()[index];
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
        speak(s.after);
        if (chapter == 1) {
            if (index == 6) { there("setblock 60 200 2 minecraft:campfire[lit=true]"); run("weather rain"); }
            if (index == 7) run("weather clear");
            if (index == 10) bridge();
        }
        index++;
        progress = 0;
        TAKEN.clear();
        player.setAttached(PROGRESS, chapter * 100 + index);
        if (index == steps().length) {
            ending = true;
            LINES.clear();
            say = 0;
            film(chapter == 2 ? River.CAMERA_END : CAMERA_END, 520);
            speak(chapter == 2 ? River.ENDING : ENDING);
        }
    }
}
