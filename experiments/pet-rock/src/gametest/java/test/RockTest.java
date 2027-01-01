package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import petrock.PetRock;
import petrock.Rock;

/** One two-minute chapter of life with Rocky (CHAPTER=1..10), ten frames a second of game time. */
public class RockTest implements FabricClientGameTest {
    private static final int LENGTH = 1200;
    private ClientGameTestContext c;
    private TestServerContext server;
    private int frame;
    private Vec3 rock = new Vec3(0.5, 100, 6.5);
    private float rockYaw = 180;

    @Override
    public void runTest(ClientGameTestContext context) {
        c = context;
        int chapter = Integer.parseInt(System.getenv().getOrDefault("CHAPTER", "1"));
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            server = game.getServer();
            c.waitTicks(40);
            run("gamemode creative @a");
            for (String rule : new String[] {"send_command_feedback false", "spawn_mobs false", "advance_weather false"}) run("gamerule " + rule);
            run("time set noon");
            run("weather clear");
            run("tp @a 0.5 100 0.5 0 15");
            run("fill -30 99 -30 30 99 45 minecraft:grass_block");
            if (chapter > 1) house();
            garden();
            run("tp @a 0.5 100 0.5 0 15");
            run("gamemode survival @a");
            run("recipe give @a *");
            run("summon petrock:rock 0.5 100 6.5 {Rotation:[180f,0f]}");
            c.waitTicks(260);
            switch (chapter) {
                case 1 -> home();
                case 2 -> walk();
                case 3 -> flying();
                case 4 -> bedtime();
                case 5 -> birthday();
                case 6 -> rain();
                case 7 -> friends();
                case 8 -> mountain();
                case 9 -> origin();
                default -> lanterns();
            }
            System.out.println("MLMC chapter " + chapter + " story ended at frame " + frame);
            wander(chapter);
        }
    }

    // ---------------- chapters ----------------

    private void home() {
        title("Chapter 1", "A house for two");
        orbit(rock, 7, 3, -60, 40, 90);
        say("Day one. Rocky needs a house. Rocky cannot hold a hammer.");
        face(12); film(30);
        walkTo(0.5, 2.5);
        turn(35, 5, 20);
        say("So I will build it. He will supervise.");
        film(20);
        build(9,
            "fill -8 99 8 -4 99 12 minecraft:spruce_planks",
            "fill -8 100 8 -8 100 12 minecraft:oak_planks", "fill -4 100 8 -4 100 12 minecraft:oak_planks", "fill -7 100 12 -5 100 12 minecraft:oak_planks", "setblock -7 100 8 minecraft:oak_planks", "setblock -5 100 8 minecraft:oak_planks",
            "fill -8 101 8 -8 101 12 minecraft:oak_planks", "fill -4 101 8 -4 101 12 minecraft:oak_planks", "fill -7 101 12 -5 101 12 minecraft:oak_planks", "setblock -7 101 8 minecraft:glass_pane", "setblock -5 101 8 minecraft:glass_pane",
            "fill -8 102 8 -4 102 8 minecraft:oak_planks", "fill -8 102 12 -4 102 12 minecraft:oak_planks", "fill -8 102 9 -8 102 11 minecraft:oak_planks", "fill -4 102 9 -4 102 11 minecraft:oak_planks",
            "fill -9 103 7 -3 103 13 minecraft:spruce_slab", "fill -8 104 8 -4 104 12 minecraft:spruce_slab", "fill -7 105 9 -5 105 11 minecraft:spruce_slab",
            "setblock -6 103 7 minecraft:lantern[hanging=false]");
        say("He says the roof is crooked. He said nothing. But I know.");
        film(40);
        walkToRock();
        say("Come and see inside");
        pickUp();
        walkTo(-5.5, 5.5);
        turn(0, 10, 15);
        walkTo(-5.5, 10);
        say("Welcome home, Rocky");
        turn(90, 15, 15); turn(-90, 10, 25); turn(180, 5, 20);
        walkTo(-5.5, 5.5);
        walkTo(0.5, 4);
        turn(-35, 10, 15);
        putDown();
        say("He chose to live outside. Typical.");
        film(40);
        orbit(rock, 5, 2.5, -70, 70, 120);
    }

    private void walk() {
        title("Chapter 2", "The long walk");
        walkToRock();
        say("Walk time. You get the good seat: my hand.");
        pickUp();
        String[] sights = {"The poppy patch. He is not impressed.", "A big tree. He respects it. Fellow slow person.", "The pond. We stay far away from the pond.", "Three pumpkins. He thinks they are cousins."};
        double[][] stops = {{8, 4}, {14, 18}, {0, 28}, {-14, 18}};
        run("fill 15 100 20 15 104 20 minecraft:oak_log");
        run("fill 13 103 18 17 105 22 minecraft:oak_leaves[persistent=true] keep");
        run("fill -4 99 31 4 99 37 minecraft:water");
        for (int x = -18; x <= -14; x += 2) run("setblock " + x + " 100 21 minecraft:pumpkin");
        for (int i = 0; i < 4; i++) {
            walkTo(stops[i][0], stops[i][1]);
            say(sights[i]);
            float[] a = anglesTo(new Vec3(i == 0 ? 9 : i == 1 ? 15 : i == 2 ? 0 : -16, i == 1 ? 103 : 100, i == 0 ? 7 : i == 1 ? 20 : i == 2 ? 33 : 21));
            turn(a[0], a[1], 20);
            film(25);
            c.getInput().pressKey(o -> o.keyJump); film(12);
            c.getInput().pressKey(o -> o.keyJump); film(12);
        }
        walkTo(0.5, 5);
        turn(0, 35, 15);
        putDown();
        say("Home again. He walked zero steps and he is exhausted.");
        face(15); film(30);
        orbit(rock, 4, 1.6, -50, 50, 100);
    }

    private void flying() {
        title("Chapter 3", "Flight school");
        walkToRock();
        say("Lesson one: a rock is not a bird");
        pickUp();
        String[] lines = {"A gentle toss", "A little more", "Medium. He is brave.", "Bigger. He is reconsidering."};
        int[] charge = {22, 26, 30, 34};
        for (int i = 0; i < 4; i++) {
            run("tp @a 0.5 100 -8.5 0 -20");
            turn(0, -20, 8);
            say(lines[i]);
            throwRock(charge[i]);
            film(10);
            walkToRock();
            say("Still in one piece. One hidden heart poorer.");
            film(10);
            pickUp();
        }
        walkTo(0.5, 5);
        turn(0, 35, 10);
        putDown();
        say("Flight school is closed. He passed. Mostly by falling.");
        face(12); film(40);
        orbit(rock, 6, 3.5, -60, 60, 100);
    }

    private void bedtime() {
        title("Chapter 4", "The Rock Bed");
        say("You said no bed. It is my 20 minutes. He gets a bed.");
        walkTo(0.5, 3);
        face(12); film(20);
        build(20, "setblock 2 100 6 minecraft:white_wool", "setblock 2 100 7 minecraft:spruce_slab", "setblock 2 101 6 minecraft:white_carpet", "setblock 2 100 5 minecraft:red_carpet", "setblock 3 100 6 minecraft:lantern");
        walkToRock();
        pickUp();
        walkTo(0.5, 5);
        say("Just try it. Look how soft.");
        film(20);
        run("time set 12800");
        say("The sun is going down");
        turn(-90, -5, 30); film(40);
        turn(0, 35, 15);
        putDown();
        run("tp @e[type=petrock:rock] 2.5 101.1 6.5 180 0");
        findRock(); face(15);
        say("Goodnight, Rocky. His eyes stay open. It is fine. It is normal.");
        film(40);
        run("time set midnight");
        for (int i = 0; i < 4; i++) { say(new String[] {"I will keep watch", "An owl would be nice here", "He is dreaming about dinosaurs", "Snore. Snore. That was me, for him."}[i]); orbit(rock, 3.5 + i, 1.5 + i * 0.6, i % 2 == 0 ? -60 : 60, i % 2 == 0 ? 60 : -60, 110); }
        turn(0, -50, 30);
        say("So many stars. Same ones he has watched for ages.");
        film(60);
    }

    private void birthday() {
        title("Chapter 5", "The birthday");
        run("time set night");
        say("Shhh. He does not know what day it is tomorrow.");
        face(12); film(30);
        build(8, "setblock -3 100 5 minecraft:red_wool", "setblock -3 101 5 minecraft:torch", "setblock 4 100 5 minecraft:blue_wool", "setblock 4 101 5 minecraft:torch", "setblock -3 100 9 minecraft:yellow_wool", "setblock -3 101 9 minecraft:torch", "setblock 4 100 9 minecraft:lime_wool", "setblock 4 101 9 minecraft:torch", "fill -2 99 4 3 99 8 minecraft:purple_concrete");
        film(30);
        run("tp @a 0.5 100 1.5 0 15");
        turn(0, -15, 10);
        run("time set day");
        say("HAPPY BIRTHDAY");
        for (int i = 0; i < 45; i++) { ease(Float.NaN, i < 20 ? -20 : Math.min(28, -20 + (i - 20) * 2.5f), 0.25f); film(1); }
        face(8);
        say("The hat. The majesty.");
        orbit(rock, 4, 1.8, -50, 50, 100);
        say("One Cand-ly Cake");
        findRock();
        run("setblock " + Mth.floor(rock.x) + " 100 " + Mth.floor(rock.z - 1) + " petrock:candly_cake");
        face(8); film(30);
        say("He is shy. I turn around.");
        turn(180, 5, 15);
        c.getInput().holdKey(o -> o.keyUp); film(20); c.getInput().releaseKey(o -> o.keyUp);
        film(45);
        face(15);
        say("Gone. Not a crumb. Where does it go?");
        walkToRock(); film(20);
        for (int i = 0; i < 12; i++) {
            run("summon minecraft:firework_rocket " + (i % 5 * 3 - 6) + " 101 " + (10 + i % 3 * 2) + " {LifeTime:20,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{explosions:[{shape:\"large_ball\",colors:[" + new int[] {16711680, 65280, 255, 16776960}[i % 4] + "]}]}}}}");
            face(0.3f); ease(Float.NaN, -15, 0.2f); film(8);
        }
    }

    private void rain() {
        title("Chapter 6", "Soggy");
        say("A beautiful day. Nothing could go wrong.");
        face(12); film(40);
        run("weather rain");
        say("Oh no");
        film(50);
        say("He DOES get wet");
        orbit(rock, 3.5, 1.5, -40, 40, 90);
        walkToRock();
        say("Emergency evacuation");
        pickUp();
        walkTo(-5.5, 5.5); turn(0, 10, 10); walkTo(-5.5, 9);
        say("Inside. Safe. Dripping.");
        turn(0, 30, 15);
        run("setblock -5 100 11 minecraft:campfire");
        run("setblock -7 100 11 minecraft:bookshelf");
        putDown();
        findRock(); face(12);
        say("A small fire. Do not sit IN it, Rocky.");
        film(60);
        for (int i = 0; i < 3; i++) { say(new String[] {"I read him a book about mountains", "He cried. Or that is still rain.", "Nearly dry"}[i]); face(0.5f); film(60); turn(i % 2 == 0 ? 40 : -40, 10, 20); film(20); face(10); }
        run("weather clear");
        say("The sun is back. He learned nothing.");
        film(30);
        walkToRock(); pickUp();
        walkTo(-5.5, 5.5); walkTo(0.5, 4); turn(0, 35, 10); putDown();
        orbit(rock, 5, 2, -60, 60, 100);
    }

    private void friends() {
        title("Chapter 7", "Visitors");
        say("I think Rocky needs more friends than just me");
        face(12); film(30);
        String[][] guests = {{"pig", "3 100 8", "A pig. The pig has questions."}, {"sheep", "-2 100 9", "A sheep. Very soft. Opposite of Rocky."}, {"chicken", "2 100 5", "A chicken. Loud."}, {"cow", "-3 100 5", "A cow. Says one word. Rocky says none."}, {"rabbit", "1 100 9", "A rabbit. Too fast for both of us."}};
        for (String[] g : guests) {
            run("summon minecraft:" + g[0] + " " + g[1]);
            say(g[2]);
            face(8); film(40);
            orbit(rock, 5, 2.2, -45, 45, 60);
        }
        say("Party. Rocky is the quiet one by the snacks.");
        walkTo(0.5, -2); face(15); film(40);
        run("kill @e[type=minecraft:pig]");
        walkToRock();
        say("Time to go home, everyone. Rocky is tired of listening.");
        pickUp(); film(10);
        for (int i = 0; i < 3; i++) { c.getInput().pressKey(o -> o.keyJump); film(12); }
        turn(0, 35, 10); putDown();
    }

    private void mountain() {
        title("Chapter 8", "The mountain");
        for (int i = 0; i < 14; i++) run("fill " + (-3 + i / 2) + " " + (100 + i) + " " + (14 + i) + " " + (4 - i / 2) + " " + (100 + i) + " 40 minecraft:stone");
        for (int i = 0; i < 14; i++) run("fill " + (-3 + i / 2) + " " + (100 + i) + " " + (14 + i) + " " + (4 - i / 2) + " " + (100 + i) + " " + (14 + i) + " minecraft:cobblestone_stairs[facing=south]");
        say("See that? Your ancestors, Rocky.");
        walkTo(0.5, 2); turn(0, -20, 20); film(30);
        walkToRock(); pickUp();
        walkTo(0.5, 12);
        say("We climb. I climb. You are carried.");
        c.getInput().holdKey(o -> o.keyUp);
        c.getInput().holdKey(o -> o.keyJump);
        for (int i = 0; i < 70 && pos().y < 113.5; i++) { ease(0, -10, 0.3f); film(1); }
        c.getInput().releaseKey(o -> o.keyJump);
        film(8);
        c.getInput().releaseKey(o -> o.keyUp);
        film(20);
        say("The top");
        turn(180, 20, 30); film(30); turn(90, 10, 30); turn(270, 10, 60); turn(180, 25, 30);
        say("You can see our house from here");
        film(50);
        Vec3 top = pos();
        orbit(top.add(0, 1, 0), 10, 5, -120, 120, 160);
        run("time set 12500");
        say("We stayed for the sunset");
        turn(90, -5, 30); film(100);
        say("Four billion years old and still likes a view");
        turn(180, 20, 30); film(40);
    }

    private void origin() {
        title("Chapter 9", "Where Rocky came from");
        build(2,
            "fill 6 100 14 6 103 14 minecraft:green_concrete", "fill 10 100 14 10 103 14 minecraft:green_concrete", "fill 6 100 17 6 103 17 minecraft:green_concrete", "fill 10 100 17 10 103 17 minecraft:green_concrete",
            "fill 5 104 14 11 108 17 minecraft:green_concrete", "fill 3 106 15 4 111 16 minecraft:green_concrete", "fill 0 110 14 4 113 17 minecraft:green_concrete", "setblock 1 112 14 minecraft:black_concrete", "fill 0 110 14 2 110 14 minecraft:white_concrete",
            "fill 12 105 15 15 106 16 minecraft:green_concrete", "fill 16 104 15 18 104 16 minecraft:green_concrete", "fill -12 99 10 -8 99 30 minecraft:water");
        say("Before he had eyes, Rocky sat at the bottom of a river");
        orbit(new Vec3(-10, 100, 18), 9, 5, 0, 70, 100);
        say("Four thousand years. Waiting for something interesting.");
        orbit(new Vec3(-10, 100, 18), 6, 3, 70, -10, 90);
        say("Then he found a dinosaur");
        orbit(new Vec3(8, 106, 15), 18, 4, -60, 40, 130);
        say("The dinosaur ate him");
        orbit(new Vec3(2, 111, 15), 9, 1, -40, 30, 110);
        say("... and out the other end he came");
        run("fill 17 100 14 20 100 17 minecraft:brown_concrete");
        run("fill 18 101 15 19 101 16 minecraft:brown_concrete");
        run("tp @e[type=petrock:rock] 19.0 102.2 16.0 180 0");
        c.waitTicks(20); findRock();
        orbit(rock, 5, 2, -45, 45, 100);
        say("He was fine. Just covered in it.");
        orbit(rock, 3, 1, 45, -45, 90);
        say("Then the rain took 65 million years to clean him off");
        run("weather rain");
        orbit(rock, 7, 4, -60, 60, 120);
        say("And he has not trusted water since");
        orbit(rock, 4, 1.5, 30, -30, 70);
        run("weather clear");
        run("tp @e[type=petrock:rock] 0.5 100 6.5 180 0");
        c.waitTicks(10); findRock();
        run("tp @a 0.5 100 2.5 0 25");
        say("Then somebody gave him eyes. Best day so far.");
        face(12); film(60);
    }

    private void lanterns() {
        title("Chapter 10", "Memory lanterns");
        run("time set 12800");
        say("One more thing. The lanterns.");
        walkTo(0.5, 2); face(10); film(30);
        double[][] spots = {{-6, 5}, {6, 5}, {8, 14}, {-8, 18}, {0, 20}};
        String[] memories = {"This one is the day we built the house", "This one is the first time he flew", "This one is the birthday hat", "This one is the rain. He insisted.", "This one is for the person who made him up"};
        for (int i = 0; i < 5; i++) {
            walkToRock(); pickUp();
            walkTo(spots[i][0], spots[i][1] - 2);
            int x = Mth.floor(spots[i][0]), z = Mth.floor(spots[i][1]);
            run("setblock " + x + " 100 " + z + " minecraft:oak_fence");
            run("setblock " + x + " 101 " + z + " minecraft:lantern");
            say(memories[i]);
            float[] a = anglesTo(new Vec3(x + 0.5, 101.3, z + 0.5));
            turn(a[0], a[1], 10);
            for (int k = 0; k < 8; k++) { run("particle minecraft:end_rod " + x + " 102 " + z + " 0.5 0.8 0.5 0.01 6"); film(5); }
            turn(a[0], 35, 8);
            putDown();
        }
        run("time set midnight");
        say("All lit");
        orbit(new Vec3(0, 101, 12), 16, 9, -90, 90, 200);
        walkToRock();
        say("Thanks for sharing him with me");
        face(20); film(80);
        findRock();
        say("See you tomorrow, Rocky");
        orbit(rock, 3, 1.2, -30, 30, 100);
    }

    /** fill whatever is left of the two minutes with quiet shots of him */
    private void wander(int chapter) {
        String[] thoughts = {"Rocky is thinking about lunch. He does not eat lunch.", "Still here. Still a rock.", "He blinked. No he did not. He cannot.", "Best pet. No walks needed. I walk him anyway.", "Quiet time", "He has not moved. Personal record."};
        int i = 0;
        findRock();
        while (frame < LENGTH) {
            say(thoughts[(chapter + i) % thoughts.length]);
            orbit(rock, 3 + (i % 3) * 2, 1.2 + (i % 3) * 1.2, i % 2 == 0 ? -55 : 55, i % 2 == 0 ? 55 : -55, 80);
            i++;
        }
    }

    // ---------------- scenery ----------------

    private void house() {
        run("fill -8 100 8 -4 102 12 minecraft:oak_planks hollow");
        run("fill -7 102 9 -5 102 11 minecraft:air");
        run("fill -9 103 7 -3 103 13 minecraft:spruce_slab");
        run("fill -8 104 8 -4 104 12 minecraft:spruce_slab");
        run("fill -6 100 8 -6 101 8 minecraft:air");
        run("setblock -7 101 8 minecraft:glass_pane");
        run("setblock -5 101 8 minecraft:glass_pane");
    }

    private void garden() {
        for (String f : new String[] {"-3 100 7 poppy", "-2 100 10 dandelion", "3 100 9 cornflower", "4 100 6 poppy", "2 100 12 dandelion", "5 100 11 allium", "-3 100 3 oxeye_daisy", "9 100 7 poppy", "10 100 6 poppy", "8 100 8 poppy"}) {
            String[] p = f.split(" ");
            run("setblock " + p[0] + " " + p[1] + " " + p[2] + " minecraft:" + p[3]);
        }
    }

    // ---------------- camera and hands ----------------

    private void run(String command) { server.runCommand(command); }

    private void say(String text) { run("title @a actionbar \"" + text + "\""); }

    private void title(String big, String small) {
        run("title @a subtitle \"" + small + "\"");
        run("title @a title \"" + big + "\"");
    }

    private void film(int frames) {
        for (int i = 0; i < frames && frame < LENGTH; i++) {
            c.waitTicks(2);
            c.takeScreenshot(TestScreenshotOptions.of(String.format("f%04d", frame++)).disableCounterPrefix());
        }
    }

    private void build(int framesEach, String... commands) {
        for (String command : commands) { run(command); film(framesEach); }
    }

    private Vec3 pos() { return c.computeOnClient(mc -> mc.player.position()); }

    private void findRock() {
        float[] found = c.computeOnClient(mc -> {
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Rock) return new float[] {(float) e.getX(), (float) e.getY(), (float) e.getZ(), e.getYRot()};
            return null;
        });
        if (found != null) { rock = new Vec3(found[0], found[1], found[2]); rockYaw = found[3]; }
    }

    private void ease(float yaw, float pitch, float part) {
        c.runOnClient(mc -> {
            if (!Float.isNaN(yaw)) mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * part);
            mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) * part);
        });
    }

    private void turn(float yaw, float pitch, int frames) {
        for (int i = 0; i < frames; i++) { ease(yaw, pitch, 1f / (frames - i)); film(1); }
    }

    /** {yaw, pitch, flat distance} from the player's eyes */
    private float[] anglesTo(Vec3 target) {
        return c.computeOnClient(mc -> {
            Vec3 d = target.subtract(mc.player.getEyePosition());
            return new float[] {(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())), (float) d.horizontalDistance()};
        });
    }

    private void face(float part) {
        if (part < 1) { float[] a = anglesTo(rock.add(0, 0.35, 0)); ease(a[0], a[1], part); return; }
        for (int i = 0; i < (int) part; i++) { float[] a = anglesTo(rock.add(0, 0.35, 0)); ease(a[0], a[1], 1f / (part - i)); film(1); }
    }

    private void walkTo(double x, double z) { walkTo(x, z, 0.7, 12); }

    private void walkTo(double x, double z, double stop, float pitch) {
        Vec3 target = new Vec3(x, 0, z);
        c.getInput().holdKey(o -> o.keyUp);
        for (int i = 0; i < 120 && frame < LENGTH; i++) {
            Vec3 d = target.subtract(pos()).multiply(1, 0, 1);
            if (d.length() < stop) break;
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            ease(yaw, pitch, i < 3 ? 0.6f : 0.9f);
            // hop over anything in the way
            if (c.computeOnClient(mc -> mc.player.horizontalCollision)) c.getInput().holdKey(o -> o.keyJump);
            else c.getInput().releaseKey(o -> o.keyJump);
            film(1);
        }
        c.getInput().releaseKey(o -> o.keyUp);
        c.getInput().releaseKey(o -> o.keyJump);
        film(3);
    }

    private void walkToRock() {
        findRock();
        walkTo(rock.x, rock.z, 2.1, 25);
        face(5);
    }

    private boolean holding() { return c.computeOnClient(mc -> mc.player.getMainHandItem().is(PetRock.ROCK_ITEM)); }

    private void pickUp() {
        for (int attempt = 0; attempt < 3 && frame < LENGTH && !holding(); attempt++) {
            findRock();
            face(5);
            c.getInput().pressKey(o -> o.keyUse);
            film(18);
            if (!holding()) walkToRock();
        }
    }

    private void putDown() {
        if (!holding()) return;
        c.waitTicks(22);
        c.getInput().pressKey(o -> o.keyUse);
        film(10);
        findRock();
    }

    private void throwRock(int charge) {
        if (!holding()) return;
        c.waitTicks(22);
        c.getInput().holdKey(o -> o.keyUse);
        film(charge / 2);
        c.getInput().holdKey(o -> o.keyAttack);
        film(6);
        c.getInput().releaseKey(o -> o.keyAttack);
        c.getInput().releaseKey(o -> o.keyUse);
        for (int i = 0; i < 20; i++) { findRock(); face(0.4f); film(1); }
    }

    /** a floating camera circling a point, angles measured from the direction Rocky is looking */
    private void orbit(Vec3 centre, double radius, double height, double from, double to, int frames) {
        if (frame >= LENGTH) return;
        findRock();
        Vec3 back = pos();
        float[] look = c.computeOnClient(mc -> new float[] {mc.player.getYRot(), mc.player.getXRot()});
        run("gamemode spectator @a");
        for (int i = 0; i < frames && frame < LENGTH; i++) {
            double t = (double) i / Math.max(1, frames - 1);
            double a = Math.toRadians(rockYaw + from + (to - from) * (t * t * (3 - 2 * t)));
            double x = centre.x - Math.sin(a) * radius, z = centre.z + Math.cos(a) * radius, y = centre.y + height - 1.62;
            run(String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f facing %.3f %.3f %.3f", x, y, z, centre.x, centre.y + 0.4, centre.z));
            film(1);
        }
        run(String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", back.x, back.y, back.z, look[0], look[1]));
        run("gamemode survival @a");
        c.waitTicks(8);
    }
}
