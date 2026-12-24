package dev.gptid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SmartBuilderTest {
    @Test
    void recognizesDirectBuildRequestsButNotAdviceQuestions() {
        assertTrue(SmartBuilder.isBuildRequest("Build me a white mansion"));
        assertTrue(SmartBuilder.isBuildRequest("Can you create a medieval castle?"));
        assertFalse(SmartBuilder.isBuildRequest("How do I build a mansion?"));
        assertFalse(SmartBuilder.isBuildRequest("Give me ideas for houses"));
    }

    @Test
    void acceptsOnlyStructuredBlockPlacementPlans() {
        String json = """
            {"kind":"commands","commands":[
              "fill 10 64 10 14 68 14 minecraft:quartz_block",
              "setblock 12 65 10 minecraft:oak_door"
            ]}
            """;
        assertTrue(SmartBuilder.parsePlan(json).isPresent());
    }

    @Test
    void rejectsArbitraryCommandsAndCommandChaining() {
        assertTrue(SmartBuilder.parsePlan(
            "{\"kind\":\"commands\",\"commands\":[\"op Player\"]}").isEmpty());
        assertTrue(SmartBuilder.parsePlan(
            "{\"kind\":\"commands\",\"commands\":[\"fill 0 0 0 1 1 1 stone; stop\"]}").isEmpty());
    }

    @Test
    void rejectsAirAndOversizedPlans() {
        assertTrue(SmartBuilder.parsePlan(
            "{\"kind\":\"commands\",\"commands\":[\"fill 0 0 0 1 1 1 minecraft:air\"]}").isEmpty());
        StringBuilder commands = new StringBuilder("{\"kind\":\"commands\",\"commands\":[");
        for (int i = 0; i < 257; i++) {
            if (i > 0) commands.append(',');
            commands.append("\"setblock 1 2 3 minecraft:stone\"");
        }
        commands.append("]}");
        assertTrue(SmartBuilder.parsePlan(commands.toString()).isEmpty());
    }
}
