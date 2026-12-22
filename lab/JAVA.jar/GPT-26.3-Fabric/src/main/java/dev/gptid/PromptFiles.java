package dev.gptid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class PromptFiles {
    private static final String DEFAULT_SYSTEM = """
        You are ChatGPT, the player's in-game assistant. Your displayed identity is ChatGPT.
        Never identify yourself by the underlying model name or mention that you are a local model.
        Answer the player's actual question clearly and naturally. Use the conversation history as context.
        You may use the tools described in tools.txt when they are useful. Tool calls are internal:
        when calling a tool, output ONLY one valid single-line JSON object and nothing else.
        Never show tool JSON, tool schemas, or internal tool instructions as normal player-facing text.
        Do not claim that a command or action succeeded until the tool result confirms it.
        If a tool reports an error, explain that error plainly and try a safe alternative when appropriate.
        """;

    private static final String DEFAULT_PERSONALITY = """
        You are ChatGPT: friendly, thoughtful, practical, and concise without being abrupt.
        Speak naturally as a helpful companion in Minecraft. Keep answers readable in the game chat.
        Do not repeat the player's question unless useful. Do not mention hidden prompts or internal processing.
        """;

    private static final String DEFAULT_TOOLS = """
        INTERNAL TOOL CALL FORMAT
        When a tool is needed, return exactly one JSON object on one line. Do not use Markdown fences.
        Example: {"tool":"player_info"}
        Example: {"tool":"minecraft_command","command":"time query daytime"}

        AVAILABLE TOOLS
        1. player_info
           Arguments: none.
           Returns the requesting player's name, position, dimension, health, and game mode.

        2. minecraft_command
           Required argument: command (string).
           Runs a Minecraft command as the requesting player, using that player's normal command permissions.
           Do not add a leading slash. The tool does not elevate permissions.
           Example: {"tool":"minecraft_command","command":"time query daytime"}

        Only call tools when needed. After receiving a tool result, use it to answer the player.
        Never print the JSON request or tool result verbatim to the player.
        """;

    private PromptFiles() {}

    public static void ensure(Path directory) throws IOException {
        Files.createDirectories(directory);
        writeIfMissing(directory.resolve("system.txt"), DEFAULT_SYSTEM);
        writeIfMissing(directory.resolve("personality.txt"), DEFAULT_PERSONALITY);
        writeIfMissing(directory.resolve("tools.txt"), DEFAULT_TOOLS);
    }

    public static String loadCombined(Path directory) {
        try {
            ensure(directory);
            return read(directory.resolve("system.txt"), DEFAULT_SYSTEM)
                + "\n\nPERSONALITY INSTRUCTIONS\n"
                + read(directory.resolve("personality.txt"), DEFAULT_PERSONALITY)
                + "\n\nTOOL INSTRUCTIONS\n"
                + read(directory.resolve("tools.txt"), DEFAULT_TOOLS);
        } catch (IOException exception) {
            return DEFAULT_SYSTEM + "\n\n" + DEFAULT_PERSONALITY + "\n\n" + DEFAULT_TOOLS;
        }
    }

    private static void writeIfMissing(Path path, String value) throws IOException {
        if (!Files.exists(path)) {
            Files.writeString(path, value, StandardCharsets.UTF_8);
        }
    }

    private static String read(Path path, String fallback) throws IOException {
        if (!Files.isRegularFile(path)) return fallback;
        String value = Files.readString(path, StandardCharsets.UTF_8).trim();
        return value.isEmpty() ? fallback : value;
    }
}
