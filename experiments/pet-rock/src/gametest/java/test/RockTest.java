package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import petrock.Rock;

/** Sixty seconds with Rocky, filmed at ten frames a second of game time. */
public class RockTest implements FabricClientGameTest {
    private ClientGameTestContext c;
    private TestServerContext server;
    private int frame;
    private boolean sneak = true;
    private Vec3 rock = new Vec3(0.5, 100, 6.5);

    @Override
    public void runTest(ClientGameTestContext context) {
        c = context;
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            server = game.getServer();
            c.waitTicks(40);
            run("gamemode creative @a");
            run("gamerule send_command_feedback false");
            run("time set noon");
            run("tp @a 0.5 100 0.5 0 15");
            run("fill -30 99 -30 30 99 45 minecraft:grass_block");
            // a little home for the two of them
            run("fill -8 100 8 -4 103 12 minecraft:oak_planks hollow");
            run("fill -8 104 8 -4 104 12 minecraft:spruce_slab");
            run("fill -6 100 8 -6 101 8 minecraft:air");
            run("setblock -7 101 8 minecraft:glass_pane");
            run("setblock -5 101 8 minecraft:glass_pane");
            for (String f : new String[] {"-3 100 7 poppy", "-2 100 10 dandelion", "3 100 9 cornflower", "4 100 6 poppy", "2 100 12 dandelion", "5 100 11 allium", "-3 100 3 oxeye_daisy"}) {
                String[] p = f.split(" ");
                run("setblock " + p[0] + " " + p[1] + " " + p[2] + " minecraft:" + p[3]);
            }
            run("tp @a 0.5 100 0.5 0 15");
            run("gamemode survival @a");
            run("recipe give @a *");
            run("summon petrock:rock 0.5 100 6.5 {Rotation:[180f,0f]}");
            c.waitTicks(260);

            say("This is Rocky. He is my pet now.");
            film(20);
            walkToRock();
            film(5);
            say("Up you come, little guy");
            pickUp();

            say("Look, Rocky, that is our house");
            turn(35, 5, 14); film(8);
            turn(-30, 8, 14);
            say("Jumping makes his eyes go wild");
            turn(0, 5, 5);
            for (int i = 0; i < 3; i++) { c.getInput().pressKey(o -> o.keyJump); film(9); }

            say("Rest here a second");
            turn(0, 35, 8);
            tap(); film(14);
            findRock(); face(8); film(8);
            pickUp();

            say("Rocky... do you want to fly?");
            turn(0, -15, 10); film(5);
            c.getInput().holdKey(o -> o.keyUse);
            film(12);
            c.getInput().holdKey(o -> o.keyAttack);
            say("Only half power. He is fragile.");
            film(12);
            c.getInput().releaseKey(o -> o.keyAttack);
            c.getInput().releaseKey(o -> o.keyUse);
            for (int i = 0; i < 14; i++) { findRock(); face(0.4f); film(1); }
            say("Coming, Rocky!");
            sneak = false;
            walkToRock();

            say("A new day... wait. It is his birthday!");
            run("time set night");
            film(10);
            run("time set day");
            for (int i = 0; i < 40; i++) { ease(Float.NaN, i < 12 ? -20 : Math.min(30, -20 + (i - 12) * 2), 0.2f); film(1); }
            findRock(); face(6);
            say("Happy birthday, Rocky!");
            film(12);

            say("One Cand-ly Cake for the birthday boy");
            server.runOnServer(s -> {
                Vec3 p = s.getPlayerList().getPlayers().get(0).position();
                Vec3 d = p.subtract(rock).multiply(1, 0, 1).normalize();
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),
                        "setblock " + Mth.floor(rock.x + d.x) + " 100 " + Mth.floor(rock.z + d.z) + " petrock:candly_cake");
            });
            face(6); film(12);
            say("He is shy. I will not look.");
            float away = c.computeOnClient(mc -> mc.player.getYRot()) + 180;
            turn(away, 5, 15);
            c.getInput().holdKey(o -> o.keyUp);
            film(18);
            c.getInput().releaseKey(o -> o.keyUp);
            film(40);
            face(15); film(5);
            say("The cake is gone. Good boy.");
            walkToRock();
            film(10);

            say("Uh oh. Rain cloud.");
            run("setblock " + Mth.floor(rock.x) + " 100 " + Mth.floor(rock.z) + " minecraft:water");
            face(6); film(25);
            say("He DOES get wet");
            film(20);
            run("fill " + Mth.floor(rock.x - 8) + " 100 " + Mth.floor(rock.z - 8) + " " + Mth.floor(rock.x + 8) + " 100 " + Mth.floor(rock.z + 8) + " minecraft:air replace minecraft:water");
            c.waitTicks(10);
            findRock(); face(6); film(5);
            say("Come here, soggy boy");
            pickUp();
            turn(c.computeOnClient(mc -> mc.player.getYRot()), 5, 10);
            say("Best pet ever. - Claude");
            System.out.println("MLMC story ends at frame " + frame);
            while (frame < 600) film(1);
        }
    }

    private void run(String command) { server.runCommand(command); }

    private void say(String text) { run("title @a actionbar \"" + text + "\""); }

    private void film(int frames) {
        for (int i = 0; i < frames && frame < 600; i++) {
            c.waitTicks(2);
            c.takeScreenshot(TestScreenshotOptions.of(String.format("f%03d", frame++)).disableCounterPrefix());
        }
    }

    private void tap() { c.getInput().pressKey(o -> o.keyUse); }

    private void findRock() {
        rock = c.computeOnClient(mc -> {
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Rock) return e.position();
            return rock;
        });
    }

    /** move the camera a fraction of the way toward an angle; NaN leaves the yaw alone */
    private void ease(float yaw, float pitch, float part) {
        c.runOnClient(mc -> {
            if (!Float.isNaN(yaw)) mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * part);
            mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) * part);
        });
    }

    private void turn(float yaw, float pitch, int frames) {
        for (int i = 0; i < frames; i++) { ease(yaw, pitch, 1f / (frames - i)); film(1); }
    }

    private float[] toRock() {
        return c.computeOnClient(mc -> {
            Vec3 d = rock.add(0, 0.35, 0).subtract(mc.player.getEyePosition());
            return new float[] {(float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                    (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())), (float) d.horizontalDistance()};
        });
    }

    /** look at him; part is how quickly (8 = over several frames, under 1 = one gentle step) */
    private void face(float part) {
        if (part < 1) { float[] a = toRock(); ease(a[0], a[1], part); return; }
        for (int i = 0; i < (int) part; i++) { float[] a = toRock(); ease(a[0], a[1], 1f / (part - i)); film(1); }
    }

    private void walkToRock() {
        findRock();
        face(8);
        c.getInput().holdKey(o -> o.keyUp);
        if (sneak) c.getInput().holdKey(o -> o.keyShift);
        for (int i = 0; i < 90 && toRock()[2] > 2.1f; i++) { face(0.5f); film(1); }
        c.getInput().releaseKey(o -> o.keyUp);
        c.getInput().releaseKey(o -> o.keyShift);
        film(4);
        face(5);
    }

    private void pickUp() {
        findRock();
        face(5);
        for (int attempt = 0; attempt < 3; attempt++) {
            tap();
            film(20);
            boolean held = c.computeOnClient(mc -> mc.player.getMainHandItem().is(petrock.PetRock.ROCK_ITEM));
            System.out.println("MLMC pickup " + held + " frame " + frame);
            if (held) return;
            walkToRock();
        }
    }
}
