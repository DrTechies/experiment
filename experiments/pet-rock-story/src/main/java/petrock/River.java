package petrock;

import static petrock.Story.Goal.*;
import static petrock.Story.collect;
import static petrock.Story.fill;
import static petrock.Story.set;
import static petrock.Story.step;

/** Chapter 2, "The River". Everything sits far east of Chapter 1. */
final class River {
    static final int X = 2000;

    static final String[] INTRO = {
        "There is a river Rocky never talks about.",
        "He sat at the bottom of it for four thousand years.",
        "Today, he asked to go back."};

    static final Story.Step[] STEPS = {
        step("Walk down to the river", REACH, X + 0.5, 200, 22.5, 4, 0,
                "Rocky: Smell that? Neither can I.", "Rocky: This is it. Mind the wet."),
        step("Pick him up before he rolls in", HOLD, 0, 0, 0, 0, 0,
                "Rocky: My old spot is upstream. West. Where the river thinks twice."),
        step("Carry him upstream to the flat stone", REACH, X - 69.5, 201, -0.5, 4, 0,
                "Rocky: There. My flat stone. It kept my shape warm.", "Rocky: Put me on it. Gently. It remembers me."),
        step("Set him on the flat stone", ROCK_AT, X - 69.5, 201, -5.5, 3, 0,
                "Rocky: Four thousand years, I sat right here.", "Rocky: Wait with me. Just a little of it."),
        step("Wait with him (hold sneak)", SIT, X - 69.5, 201, -5.5, 6, 200,
                "Rocky: You lasted ten seconds. The crab lasted nine.", "Rocky: Something is missing. My river things. The current spread them about."),
        collect("Find the 5 river treasures on the far bank (use the stepping stones)",
                new double[][] {{X - 50, -40}, {X - 20, -62}, {X + 24, -34}, {X + 62, -50}, {X + 78, -22}},
                "Rocky: A button. A blue pebble. A tooth. A spoon. Half a spoon.", "Rocky: The Heron will want these. The Heron wants everything."),
        step("Fetch Rocky from the flat stone", HOLD, 0, 0, 0, 0, 0,
                "Rocky: You came back for me. The river never did that."),
        step("Take him to the Heron, downstream on the north bank", ROCK_AT, X + 40.5, 200, -20.5, 4, 0,
                "Heron: YOU. The quiet one.", "Rocky: Hello, Heron. You got shorter.", "Heron: I am a chicken now. Times are hard.",
                "Heron: For half a spoon I will tell you this. The sun used to sit in the water beside you.", "Heron: It talked. You pretended to be a rock.", "Rocky: I am a rock."),
        step("Pick him up. There is a waterfall to the north", HOLD, 0, 0, 0, 0, 0,
                "Rocky: Behind the water. I hid something there. I think. I forget loudly."),
        step("Go behind the waterfall", REACH, X + 0.5, 200, -84.5, 4, 0,
                "Rocky: Dark. Damp. Lovely."),
        collect("Find the 3 wall paintings in the cave", new double[][] {{X - 7, -87}, {X + 7, -87}, {X, -89}},
                "Rocky: The first: a river, with two suns. One up. One down.", "Rocky: The second: the one below is laughing.", "Rocky: The third: a lump saying nothing. Next to it, every day."),
        step("Walk him back to the south bank", REACH, X + 0.5, 200, 24.5, 5, 0,
                "Rocky: Throw me across. Back to the north bank.", "Rocky: I want to skip. I have watched other rocks do it. Showoffs."),
        Story.thrown("Throw Rocky across the river (hold right-click 1s, then let go)", X + 0.5, 200, -10.5, 9,
                "Rocky: ONE skip. I counted one.", "Rocky: It was a very long one."),
        step("Bring him back to the campfire", ROCK_AT, X + 20.5, 200, 40.5, 5, 0,
                "Rocky: Sit. The water goes gold about now."),
        step("Sit by the fire with him (hold sneak)", SIT, X + 20.5, 200, 40.5, 6, 200),
    };

    static final String[] ENDING = {
        "Rocky: Every morning it sat in the river and talked to me.",
        "Rocky: Four thousand years. I never answered once.",
        "Rocky: One day it said: I am so tired. Will you stay?",
        "Rocky: I said... maybe.",
        "Rocky: Then a dinosaur drank the river.",
        "End of Chapter 2: The River.  Chapter 3, Inside the Dinosaur, is not built yet."};

    static final double[][] CAMERA_INTRO = {
        {X - 95, 240, 60, X - 40, 200, 0}, {X + 10, 215, 40, X + 30, 199, 0}, {X + 6, 203, 52, X + 0.5, 201, 30}};
    static final double[][] CAMERA_END = {
        {X + 28, 204, 46, X + 20.5, 200.5, 40.5}, {X + 20, 207, 52, X + 20, 200, 10}, {X + 20, 206, 44, X + 120, 214, 10}};

    /** where the middle of the river is at this x */
    private static int bend(int x) { return (int) Math.round(Math.sin((x + 70) / 28.0) * 6 - 2); }

    static void build() {
        for (int x = -96; x <= 96; x += 48) for (int z = -110; z <= 96; z += 48) {
            fill(X + x, 196, z, X + Math.min(96, x + 47), 198, Math.min(96, z + 47), "minecraft:dirt");
            fill(X + x, 199, z, X + Math.min(96, x + 47), 199, Math.min(96, z + 47), "minecraft:grass_block");
        }
        // the river
        for (int x = -96; x <= 96; x += 4) {
            int mid = bend(x), end = X + Math.min(96, x + 3);
            fill(X + x, 199, mid - 10, end, 199, mid + 10, "minecraft:sand");
            fill(X + x, 197, mid - 7, end, 197, mid + 7, "minecraft:gravel");
            fill(X + x, 198, mid - 7, end, 199, mid + 7, "minecraft:water");
        }
        // the flat stone, and two lots of stepping stones
        fill(X - 72, 198, -7, X - 68, 200, -4, "minecraft:smooth_stone");
        for (int x : new int[] {-40, 44}) for (int z = bend(x) - 8; z <= bend(x) + 8; z += 3) fill(X + x, 198, z, X + x + 1, 199, z + 1, "minecraft:stone");
        // steps up onto the flat stone from the south bank
        for (int z = -3; z <= bend(-70) + 9; z++) fill(X - 70, 198, z, X - 69, 199, z, "minecraft:cobblestone");
        // willows, reeds and flowers
        java.util.Random random = new java.util.Random(8);
        for (int i = 0; i < 110; i++) {
            int x = random.nextInt(184) - 92, z = random.nextInt(170) - 78, h = 4 + random.nextInt(3);
            if (Math.abs(z - bend(x)) < 16 || Math.abs(x) < 9 || (Math.abs(x - 20) < 9 && Math.abs(z - 40) < 9)) continue;
            String wood = random.nextInt(3) == 0 ? "mangrove" : "oak";
            fill(X + x - 2, 199 + h, z - 2, X + x + 2, 200 + h, z + 2, "minecraft:" + wood + "_leaves[persistent=true]");
            fill(X + x, 200, z, X + x, 199 + h, z, "minecraft:" + wood + "_log");
        }
        String[] plants = {"short_grass", "short_grass", "fern", "blue_orchid", "dandelion", "cornflower"};
        for (int i = 0; i < 420; i++) set(X + random.nextInt(190) - 95, 200, random.nextInt(186) - 92, "minecraft:" + plants[random.nextInt(plants.length)] + " keep");
        // the camp
        set(X + 20, 200, 42, "minecraft:campfire");
        set(X + 23, 200, 40, "minecraft:oak_log[axis=z]");
        set(X + 17, 200, 40, "minecraft:oak_log[axis=z]");
        // the cliff, its cave, and the waterfall
        fill(X - 30, 200, -96, X + 30, 214, -80, "minecraft:stone");
        fill(X - 30, 215, -96, X + 30, 215, -80, "minecraft:grass_block");
        fill(X - 9, 200, -90, X + 9, 205, -82, "minecraft:air");
        fill(X - 2, 200, -81, X + 2, 203, -80, "minecraft:air");
        set(X - 7, 201, -91, "minecraft:chiseled_sandstone");
        set(X + 7, 201, -91, "minecraft:chiseled_sandstone");
        set(X, 201, -91, "minecraft:chiseled_sandstone");
        set(X - 5, 204, -86, "minecraft:sea_lantern");
        set(X + 5, 204, -86, "minecraft:sea_lantern");
        fill(X - 3, 213, -79, X + 3, 213, -79, "minecraft:water");
        // the Heron
        Story.there("summon minecraft:chicken " + (X + 40) + ".5 200 -22.5 {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,CustomName:\"Heron\",CustomNameVisible:1b}");
    }
}
