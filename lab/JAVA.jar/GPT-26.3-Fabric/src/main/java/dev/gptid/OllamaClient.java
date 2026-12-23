package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;

/** Routes requests through the provider explicitly selected in the YACL config. */
public final class OllamaClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8)).build();
    private static Process llamaServer;

    private OllamaClient() {}

    public static CompletableFuture<Boolean> healthCheck() {
        GptConfig config = GptConfig.current();
        if (config.provider == GptConfig.Provider.NONE) return CompletableFuture.completedFuture(false);
        if (config.provider == GptConfig.Provider.OLLAMA) {
            return ollamaApiCall("check").thenApply(text -> {
                if (text == null) return false;
                String status = text.toLowerCase(java.util.Locale.ROOT);
                return !status.startsWith("error:")
                    && !status.contains("not responding")
                    && !status.contains("not running")
                    && status.startsWith("ollama is running");
            });
        }
        return CompletableFuture.completedFuture(config.provider == GptConfig.Provider.OPENAI_COMPATIBLE
            ? !config.endpoint.isBlank() : !config.llamaCppExecutable.isBlank() && !config.llamaCppModelPath.isBlank());
    }

    public static CompletableFuture<String> ask(String systemPrompt, String memoryPrompt, JsonArray history) {
        return askWithModel(systemPrompt, memoryPrompt, history, false);
    }

    /** Same provider transport, but with its own planning model setting and separate transcript. */
    public static CompletableFuture<String> askPlanner(String plannerPrompt, String memoryPrompt, JsonArray planningHistory) {
        return askWithModel(plannerPrompt, memoryPrompt, planningHistory, true);
    }

    private static CompletableFuture<String> askWithModel(String systemPrompt, String memoryPrompt,
                                                           JsonArray history, boolean planner) {
        GptConfig config = GptConfig.current();
        String model = GptConfig.selectedModel(planner);
        return switch (config.provider) {
            case NONE -> CompletableFuture.completedFuture(
                "No AI provider selected. Open /gptid-config, choose a provider, configure it, then Save and exit.");
            case OLLAMA -> ollamaChat(model, systemPrompt, memoryPrompt, history, config.autoSetupOllama);
            case OPENAI_COMPATIBLE -> openAiCompatible(config.endpoint, config.apiKey, model,
                systemPrompt, memoryPrompt, history);
            case LLAMA_CPP -> startLlamaCpp(config).thenCompose(ready -> ready
                ? openAiCompatible("http://127.0.0.1:" + config.llamaCppPort + "/v1", "", model,
                    systemPrompt, memoryPrompt, history)
                : CompletableFuture.completedFuture("llama.cpp did not start. Check the executable path and GGUF model path in /gptid-config."));
        };
    }

    public static CompletableFuture<String> checkOllama() {
        return ollamaApiCall("check");
    }

    public static CompletableFuture<String> setupOllama() {
        return ollamaApiCall("ensureReady");
    }

    private static CompletableFuture<String> ollamaChat(String model, String systemPrompt,
                                                          String memoryPrompt, JsonArray history,
                                                          boolean allowAutomaticSetup) {
        try {
            Class<?> api = Class.forName("dev.gptid.ollamaapi.OllamaApi");
            var method = api.getMethod(allowAutomaticSetup ? "chat" : "chatExisting",
                String.class, String.class, String.class, JsonArray.class);
            Object value = method.invoke(null, model, systemPrompt, memoryPrompt, boundedHistory(history));
            if (value instanceof CompletableFuture<?> future) {
                return future.thenApply(result -> result == null ? "Ollama API returned no result." : result.toString());
            }
            return CompletableFuture.completedFuture("Ollama API bridge returned an invalid response.");
        } catch (ReflectiveOperationException error) {
            return CompletableFuture.completedFuture("Required Ollama API companion mod is missing or incompatible: " + error.getMessage());
        }
    }

    private static CompletableFuture<String> ollamaApiCall(String action) {
        try {
            Class<?> api = Class.forName("dev.gptid.ollamaapi.OllamaApi");
            Object result;
            if (action.equals("check")) {
                result = api.getMethod("check").invoke(null);
            } else {
                result = api.getMethod("ensureReady", String.class).invoke(null, GptConfig.selectedModel(false));
            }
            if (result instanceof CompletableFuture<?> future) {
                return future.thenApply(value -> value == null ? "Ollama API returned no result." : value.toString());
            }
            return CompletableFuture.completedFuture("Ollama API bridge returned an invalid response.");
        } catch (ReflectiveOperationException error) {
            return CompletableFuture.completedFuture("Required Ollama API companion mod is missing or incompatible: " + error.getMessage());
        }
    }

    private static CompletableFuture<Boolean> startLlamaCpp(GptConfig config) {
        return CompletableFuture.supplyAsync(() -> {
            Path executable = Path.of(config.llamaCppExecutable.trim());
            Path model = Path.of(config.llamaCppModelPath.trim());
            if (!Files.isRegularFile(executable) || !Files.isRegularFile(model)) return false;
            try {
                if (llamaServer != null && llamaServer.isAlive()) return true;
                Path log = FabricLoader.getInstance().getGameDir().resolve("gptid").resolve("logs").resolve("llama-server.log");
                Files.createDirectories(log.getParent());
                llamaServer = new ProcessBuilder(executable.toString(), "-m", model.toString(),
                    "--host", "127.0.0.1", "--port", Integer.toString(config.llamaCppPort))
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
                for (int i = 0; i < 45; i++) {
                    if (llamaServer == null || !llamaServer.isAlive()) return false;
                    if (probe("http://127.0.0.1:" + config.llamaCppPort + "/v1/models")) return true;
                    Thread.sleep(1000);
                }
            } catch (Exception ignored) {}
            return false;
        });
    }

    private static boolean probe(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(2)).GET().build();
            return HTTP.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() < 500;
        } catch (Exception ignored) { return false; }
    }

    private static CompletableFuture<String> openAiCompatible(String baseUrl, String apiKey, String model,
                                                               String systemPrompt, String memoryPrompt,
                                                               JsonArray history) {
        String endpoint = normalizeChatEndpoint(baseUrl);
        if (endpoint == null) return CompletableFuture.completedFuture("The configured OpenAI-compatible endpoint is invalid.");
        if (!isLoopbackEndpoint(baseUrl) && !GptConfig.current().allowRemoteProvider) {
            return CompletableFuture.completedFuture(
                "Remote AI endpoints are blocked. Open /gptid-config and enable Allow remote endpoint first. Remote providers may bill the provider account.");
        }
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        JsonArray messages = new JsonArray();
        addMessage(messages, "system", systemPrompt);
        if (memoryPrompt != null && !memoryPrompt.isBlank()) {
            addMessage(messages, "system", "PLAYER LONG-TERM MEMORY:\n" + memoryPrompt);
        }
        for (JsonElement element : boundedHistory(history)) {
            JsonObject item = element.getAsJsonObject();
            String role = item.get("role").getAsString();
            String content = item.get("content").getAsString();
            if (role.equals("tool")) addMessage(messages, "user",
                "[Internal result from " + (item.has("tool_name") ? item.get("tool_name").getAsString() : "tool")
                    + "]\n" + content);
            else if (Set.of("user", "assistant", "system").contains(role)) addMessage(messages, role, content);
        }
        body.add("messages", messages);
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(endpoint))
            .timeout(Duration.ofMinutes(3))
            .header("Content-Type", "application/json");
        if (apiKey != null && !apiKey.isBlank()) request.header("Authorization", "Bearer " + apiKey.trim());
        request.POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        return HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> parseOpenAiResponse(response.statusCode(), response.body()))
            .exceptionally(error -> "AI provider request failed: " + rootMessage(error));
    }

    private static boolean isLoopbackEndpoint(String raw) {
        try {
            String host = URI.create(raw.trim()).getHost();
            return host != null && (host.equalsIgnoreCase("localhost")
                || host.equals("127.0.0.1") || host.equals("::1")
                || host.equals("0:0:0:0:0:0:0:1"));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static String normalizeChatEndpoint(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) return null;
        String url = baseUrl.trim();
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null;
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        if (url.endsWith("/chat/completions")) return url;
        if (url.endsWith("/v1")) return url + "/chat/completions";
        return url + "/v1/chat/completions";
    }

    private static JsonArray boundedHistory(JsonArray history) {
        JsonArray result = new JsonArray();
        if (history == null) return result;
        Deque<JsonObject> selected = new ArrayDeque<>();
        int chars = 0;
        for (int i = history.size() - 1; i >= 0 && selected.size() < 100; i--) {
            JsonElement item = history.get(i);
            if (!item.isJsonObject()) continue;
            JsonObject json = item.getAsJsonObject();
            if (!json.has("role") || !json.has("content")) continue;
            String role = json.get("role").getAsString();
            if (!Set.of("user", "assistant", "tool", "system").contains(role)) continue;
            String content = json.get("content").getAsString();
            if (chars + content.length() > 40000 && !selected.isEmpty()) break;
            JsonObject copy = new JsonObject();
            copy.addProperty("role", role);
            copy.addProperty("content", content);
            if (json.has("tool_name")) copy.addProperty("tool_name", json.get("tool_name").getAsString());
            selected.addFirst(copy);
            chars += content.length();
        }
        selected.forEach(result::add);
        return result;
    }

    private static void addMessage(JsonArray list, String role, String content) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", content == null ? "" : content);
        list.add(message);
    }

    private static String parseOpenAiResponse(int status, String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (status < 200 || status >= 300) {
                String detail = root.has("error") ? root.get("error").toString() : body;
                return "AI provider returned HTTP " + status + ": " + shorten(detail, 600);
            }
            JsonArray choices = root.getAsJsonArray("choices");
            if (choices == null || choices.isEmpty()) return "AI provider returned no choices.";
            JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
            if (message == null || !message.has("content")) return "AI provider returned no message content.";
            return message.get("content").getAsString();
        } catch (RuntimeException error) {
            return "AI provider returned an unreadable response (HTTP " + status + ").";
        }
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
