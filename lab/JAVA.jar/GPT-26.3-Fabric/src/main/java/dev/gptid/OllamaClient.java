package dev.gptid;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.*;
import com.google.gson.*;

public final class OllamaClient {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final Gson GSON = new Gson();
    private OllamaClient() {}
    public static CompletableFuture<String> ask(String prompt) {
        JsonObject body = new JsonObject();
        body.addProperty("model", "qwen2.5:0.5b");
        body.addProperty("prompt", prompt);
        body.addProperty("stream", false);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:11434/api/generate"))
            .timeout(Duration.ofSeconds(90)).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body))).build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> {
                if (response.statusCode()/100 != 2) return "Ollama returned HTTP " + response.statusCode();
                JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
                return result.has("response") ? result.get("response").getAsString() : "(empty response)";
            }).exceptionally(error -> "Cannot reach Ollama at localhost:11434: " + error.getMessage());
    }
}
