package multicommand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class MultiCommand {
    /** Stands in for a line break inside the one-line chat box. */
    public static final String BREAK = "\u23CE";
    private static final int COMMANDS_PER_TICK = 5;
    private static final ArrayDeque<String> QUEUE = new ArrayDeque<>();
    private static int chatCooldown;
    public static EditBox chatBox;

    /** Returns true if the chat input was taken over by this mod. */
    public static boolean submit(String text) {
        System.out.println("MLMC submit " + text);
        String trimmed = text.strip();
        if (trimmed.equals("/mlmc") || trimmed.startsWith("/mlmc ")) {
            runFile(trimmed.substring(5).strip());
            return true;
        }
        if (!trimmed.contains(BREAK)) return false;
        boolean commands = trimmed.startsWith("/");
        for (String line : trimmed.split(BREAK)) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            QUEUE.add(commands && !line.startsWith("/") ? "/" + line : line);
        }
        return true;
    }

    private static void runFile(String name) {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("mlmc");
        try {
            Files.createDirectories(folder);
            if (name.isEmpty()) { say("Usage: /mlmc <file>  (files go in " + folder + ")"); return; }
            Path file = folder.resolve(name.endsWith(".mlmc") ? name : name + ".mlmc").normalize();
            if (!file.startsWith(folder) || !Files.isRegularFile(file)) { say("No such file: " + file); return; }
            int added = 0;
            for (String line : Files.readString(file).replace("\uFEFF", "").split("\\R")) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                QUEUE.add(line.startsWith("/") ? line : "/" + line);
                added++;
            }
            say("Running " + added + " commands from " + file.getFileName());
        } catch (IOException e) {
            say("Could not read file: " + e.getMessage());
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { QUEUE.clear(); return; }
        if (chatCooldown > 0) chatCooldown--;
        for (int i = 0; i < COMMANDS_PER_TICK && !QUEUE.isEmpty(); i++) {
            String next = QUEUE.peek();
            if (next.startsWith("/")) {
                System.out.println("MLMC send " + next);
                mc.player.connection.sendCommand(QUEUE.poll().substring(1));
            } else {
                // chat is paced so a server does not kick for spam
                if (chatCooldown > 0) return;
                mc.player.connection.sendChat(QUEUE.poll());
                chatCooldown = 20;
                return;
            }
        }
    }

    public static boolean idle() { return QUEUE.isEmpty(); }

    private static void say(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal(message));
    }
}
