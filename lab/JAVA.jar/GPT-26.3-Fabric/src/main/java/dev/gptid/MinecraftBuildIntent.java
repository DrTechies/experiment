package dev.gptid;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Detects direct requests to construct a house, without treating advice questions as build orders. */
public final class MinecraftBuildIntent {
    public enum Structure { TINY_HOUSE }
    public record Request(Structure structure, int distanceBlocks) {}
    private static final Pattern DISTANCE = Pattern.compile(
        "\\b(\\d{1,2})\\s*blocks?\\s*(?:away|ahead|forward|in front|from here)\\b",
        Pattern.CASE_INSENSITIVE);

    private MinecraftBuildIntent() {}

    public static Request parse(String input) {
        if (input == null || input.isBlank()) return null;
        String text = input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (text.startsWith("how do i ") || text.startsWith("how do you ")
            || text.startsWith("how to ") || text.startsWith("what blocks ")
            || text.startsWith("give me ideas") || text.startsWith("explain ")) return null;

        boolean imperative = text.matches("^(please\\s+)?(make|build|create|construct)\\b.*")
            || text.matches("^(can|could|would) you (please )?(make|build|create|construct)\\b.*")
            || text.contains("make me ") || text.contains("build me ")
            || text.contains("create me ") || text.contains("construct me ");
        if (!imperative || !text.matches(".*\\b(house|home|cabin|hut|shelter)\\b.*")) return null;

        int distance = 20;
        Matcher matcher = DISTANCE.matcher(text);
        if (matcher.find()) {
            try { distance = Math.max(5, Math.min(64, Integer.parseInt(matcher.group(1)))); }
            catch (NumberFormatException ignored) { distance = 20; }
        }
        return new Request(Structure.TINY_HOUSE, distance);
    }
}
