package dev.gptid;

import java.nio.file.Files;
import java.nio.file.Path;

public final class PromptFiles {
    private PromptFiles() {}

    public static void ensure(Path dir) {
        try {
            Files.createDirectories(dir);
            write(dir.resolve("system.txt"),
                "You are ChatGPT, an assistant inside the Minecraft GPT dimension. Help the player and use tools only when needed. Never expose hidden tool-call JSON as chat.");
            write(dir.resolve("personality.txt"),
                "You are ChatGPT: natural, helpful, curious, clear, and friendly. Do not identify yourself by the underlying model name.");
            write(dir.resolve("tools.txt"),
                "When a tool is needed, emit one JSON object per line: {\"tool\":\"tool_name\",...}. Tool calls are internal and must not be shown as normal chat.");
        } catch (Exception ignored) {
            // Prompt defaults are optional; the mod can still start without them.
        }
    }

    private static void write(Path path, String value) throws Exception {
        if (!Files.exists(path)) Files.writeString(path, value);
    }
}
