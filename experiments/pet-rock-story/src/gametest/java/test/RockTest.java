package test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import petrock.Story;

public class RockTest implements FabricClientGameTest {
    private ClientGameTestContext c;
    private TestServerContext server;

    @Override
    public void runTest(ClientGameTestContext context) {
        c = context;
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(s -> s.setAllowCommands(true)).create()) {
            server = game.getServer();
            c.waitTicks(40);
            command("rockstory start");
            c.waitTicks(135);
            shot("01-walk");
            c.waitTicks(90);
            shot("02-dance");
            c.waitTicks(160);
            shot("03-cutscene");
            c.waitTicks(220);
            c.waitTicks(120);
            check("the intro finished on step 0", 0);
            shot("04-first-mission");
            // step 0: walk to the tree
            server.runCommand("execute in petrock:story run tp @a 0.5 200 58 0 30");
            c.waitTicks(20);
            check("reached Rocky", 1);
            shot("05-rocky-talks");
            c.getInput().pressKey(o -> o.keyUse);
            c.waitTicks(30);
            check("picked him up", 2);
            for (int i = 0; i < 4; i++) { c.getInput().holdKey(o -> o.keyJump); c.waitTicks(4); c.getInput().releaseKey(o -> o.keyJump); c.waitTicks(15); }
            check("jumped three times", 3);
            server.runCommand("execute in petrock:story run tp @a 60.5 200 -1 0 30");
            c.waitTicks(30);
            check("carried him to camp", 4);
            c.getInput().pressKey(o -> o.keyUse);
            c.waitTicks(40);
            check("put him down", 5);
            shot("06-camp");
            for (String spot : new String[] {"-44.5 200 -5.5", "-61.5 200 40.5", "28.5 200 -34.5", "80.5 200 45.5", "-19.5 200 85.5"}) {
                server.runCommand("execute in petrock:story run tp @a " + spot);
                c.waitTicks(8);
            }
            check("gathered the sticks", 6);
            for (int i = 6; i < 10; i++) { command("rockstory skip"); c.waitTicks(10); }
            server.runCommand("execute in petrock:story run tp @a 0.5 207 -86.5 180 10");
            c.waitTicks(20);
            shot("07-gap");
            command("rockstory skip");
            server.runCommand("execute in petrock:story run tp @a 0.5 207 -99 180 15");
            c.waitTicks(20);
            shot("08-island");
            for (int i = 11; i < 15; i++) { command("rockstory skip"); c.waitTicks(10); }
            c.waitTicks(420);
            shot("09-ending");
            c.waitTicks(240);
            shot("10-cake-loading");
            c.waitTicks(560);
            chapter("chapter 2 followed on by itself", 2, 0);
            shot("11-river");
            server.runCommand("execute in petrock:story run tp @a 2000.5 200 23 180 20");
            c.waitTicks(60);
            chapter("reached the river", 2, 1);
            server.runCommand("execute in petrock:story run tp @a 2000.5 200 28 0 35");
            c.waitTicks(10);
            shot("12-mossy");
            command("rockstory skip");
            server.runCommand("execute in petrock:story run tp @a -0 230 0");
            command("rockstory skip");
            server.runCommand("execute in petrock:story run tp @a 1930.5 201 -4 180 20");
            c.waitTicks(40);
            shot("13-flat-stone");
            for (int i = 0; i < 12; i++) { command("rockstory skip"); c.waitTicks(10); }
            c.waitTicks(300);
            shot("14-river-end");
            c.waitTicks(700);
            server.runOnServer(s -> System.out.println("MLMC " + (!Story.running() ? "ok" : "FAILED (step " + Story.step() + ")") + " chapter 2 ends and sends you home: "
                    + s.getPlayerList().getPlayers().get(0).level().dimension().identifier()));
        }
    }

    private void chapter(String what, int chapter, int step) {
        server.runOnServer(s -> System.out.println("MLMC " + (Story.running() && Story.chapter() == chapter && Story.step() == step ? "ok " : "FAILED (chapter " + Story.chapter() + " step " + Story.step() + ") ") + what));
    }

    private void command(String command) { c.runOnClient(mc -> mc.player.connection.sendCommand(command)); }

    private void shot(String name) { c.takeScreenshot(name); }

    private void check(String what, int step) {
        server.runOnServer(s -> System.out.println("MLMC " + (Story.running() && Story.step() == step ? "ok " : "FAILED (step " + Story.step() + ") ") + what));
    }
}
