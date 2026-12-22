package dev.gptid;

import java.util.Locale;
import java.util.Set;

/** Normalizes the friendly aliases accepted by /gptid spawn <target>. */
public final class GptSpawnTarget {
    public enum Kind { PORTAL, CHATGPT, NONE, UNKNOWN }

    private static final Set<String> CHATGPT_ALIASES = Set.of(
        "chatgpt", "gpt", "ai", "me", "steve", "agent", "artificial",
        "intelligence", "artificial intelligence", "artificial intellgince", "gptid:chatgpt"
    );

    private GptSpawnTarget() {}

    public static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    public static Kind parse(String value) {
        String target = normalize(value);
        if (target.equals("portal")) return Kind.PORTAL;
        if (target.equals("none") || target.equals("nothingness") || target.equals("gptid:none")) {
            return Kind.NONE;
        }
        return CHATGPT_ALIASES.contains(target) ? Kind.CHATGPT : Kind.UNKNOWN;
    }
}
