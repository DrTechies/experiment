package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;

public final class OllamaClient {
    private static final String ENDPOINT = "http://127.0.0.1:11434/api/chat";
    private static final String MODEL = OllamaManager.MODEL;
    private static final int MAX_HISTORY_MESSAGES = 100;
    private static final int MAX_HISTORY_CHARS = 40_000;

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .build();

    private OllamaClient() {}

    public static CompletableFuture<Boolean> healthCheck() {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:11434/api/tags"))
            .timeout(Duration.ofSeconds(8)).GET().build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.discarding())
            .thenApply(response -> response.statusCode() >= 200 && response.statusCode() < 300)
            .exceptionally(ignored -> false);
    }

    public static CompletableFuture<String> ask(String systemPrompt, String memoryPrompt, JsonArray history) {
        return OllamaManager.ensureReady(FabricLoader.getInstance().getGameDir())
            .thenCompose(setup -> setup.ready()
                ? askReady(systemPrompt, memoryPrompt, history)
                : CompletableFuture.completedFuture("Local Ollama setup did not finish: " + setup.message()));
    }

    private static CompletableFuture<String> askReady(String systemPrompt, String memoryPrompt, JsonArray history) {
        JsonObject body = new JsonObject();
        body.addProperty("model", MODEL);

        JsonArray messages = new JsonArray();
        JsonObject system = new JsonObject();
        system.addProperty("role", "system");
        system.addProperty("content", systemPrompt);
        messages.add(system);

        if (memoryPrompt != null && !memoryPrompt.isBlank()) {
            JsonObject memory = new JsonObject();
            memory.addProperty("role", "system");
            memory.addProperty("content",
                "PLAYER LONG-TERM MEMORY (saved across sessions):\n" + memoryPrompt +
                "\nUse only relevant facts. Do not invent additional memories.");
            messages.add(memory);
        }

        StringBuilder compressedContext = new StringBuilder();
        List<JsonObject> dialogue = new ArrayList<>();
        Deque<JsonObject> selected = boundedHistory(history);
        for (JsonObject message : selected) {
            String role = message.get("role").getAsString();
            String content = message.get("content").getAsString();

            if (role.equals("system")) {
                compressedContext.append(content).append('\n');
                continue;
            }

            JsonObject item = new JsonObject();
            if (role.equals("tool")) {
                item.addProperty("role", "user");
                String toolName = message.has("tool_name")
                    ? message.get("tool_name").getAsString() : "internal tool";
                item.addProperty("content", "[Internal result from " + toolName + "]\n" + content);
            } else {
                item.addProperty("role", role);
                item.addProperty("content", content);
            }
            dialogue.add(item);
        }

        if (compressedContext.length() > 0) {
            JsonObject summary = new JsonObject();
            summary.addProperty("role", "system");
            summary.addProperty("content", "OLDER CONVERSATION SUMMARY:\n" + compressedContext);
            messages.add(summary);
        }
        for (JsonObject item : dialogue) messages.add(item);

        body.add("messages", messages);
        body.addProperty("stream", false);
        JsonObject options = new JsonObject();
        options.addProperty("temperature", 0.65);
        options.addProperty("num_ctx", 8192);
        body.add("options", options);

        HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT))
            .timeout(Duration.ofSeconds(120))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();

        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> parseResponse(response.statusCode(), response.body()))
            .exceptionally(error -> "Cannot reach Ollama at " + ENDPOINT + ": " + rootMessage(error));
    }

    private static Deque<JsonObject> boundedHistory(JsonArray history) {
        Deque<JsonObject> selected = new ArrayDeque<>();
        int characters = 0;
        for (int i = history.size() - 1; i >= 0 && selected.size() < MAX_HISTORY_MESSAGES; i--) {
            JsonElement element = history.get(i);
            if (!element.isJsonObject()) continue;
            JsonObject item = element.getAsJsonObject();
            if (!item.has("role") || !item.has("content")) continue;

            String role = item.get("role").getAsString();
            if (!Set.of("user", "assistant", "tool", "system").contains(role)) continue;
            String content = item.get("content").getAsString();
            if (characters + content.length() > MAX_HISTORY_CHARS && !selected.isEmpty()) break;

            JsonObject copy = new JsonObject();
            copy.addProperty("role", role);
            copy.addProperty("content", content);
            if (item.has("tool_name")) copy.addProperty("tool_name", item.get("tool_name").getAsString());
            selected.addFirst(copy);
            characters += content.length();
        }
        return selected;
    }

    private static String parseResponse(int status, String body) {
        JsonObject result;
        try {
            result = JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException exception) {
            return "Ollama returned HTTP " + status + " with an unreadable response: " + shorten(body, 500);
        }

        if (status < 200 || status >= 300) {
            String detail = result.has("error") ? result.get("error").getAsString() : body;
            String message = "Ollama returned HTTP " + status + ": " + detail;
            if (status == 404 && detail.toLowerCase().contains("model")) {
                message += " — install the configured model with: ollama pull " + MODEL;
            }
            return message;
        }

        if (result.has("message") && result.get("message").isJsonObject()) {
            JsonObject message = result.getAsJsonObject("message");
            if (message.has("content")) return message.get("content").getAsString();
        }
        return "Ollama returned a successful response, but it contained no message content.";
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private static String shorten(String value, int limit) {
        if (value == null) return "";
        return value.length() <= limit ? value : value.substring(0, limit) + "...";
    }
}
