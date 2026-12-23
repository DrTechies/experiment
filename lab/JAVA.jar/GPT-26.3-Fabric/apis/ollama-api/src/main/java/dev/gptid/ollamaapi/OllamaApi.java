package dev.gptid.ollamaapi;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Public bridge used by GPT Dimension. This companion mod owns Ollama installation,
 * daemon startup, model pulls and local chat requests.
 */
public final class OllamaApi {
    public static final String DEFAULT_MODEL = "qwen2.5:0.5b";
    private static final URI TAGS = URI.create("http://127.0.0.1:11434/api/tags");
    private static final URI PULL = URI.create("http://127.0.0.1:11434/api/pull");
    private static final URI CHAT = URI.create("http://127.0.0.1:11434/api/chat");
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8)).build();
    private static CompletableFuture<String> setupInFlight;
    private static Process daemon;

    private OllamaApi() {}

    /** Returns a non-mutating status report. */
    public static CompletableFuture<String> check() {
        return CompletableFuture.supplyAsync(() -> {
            String tags = fetch(TAGS, 5);
            if (tags == null) return "Ollama API is not responding on 127.0.0.1:11434.";
            return "Ollama is running. Installed models: " + installedModels(tags);
        });
    }

    /** Installs/starts Ollama if needed and pulls the selected model only when absent. */
    public static synchronized CompletableFuture<String> ensureReady(String requestedModel) {
        String model = cleanModel(requestedModel);
        if (setupInFlight != null && !setupInFlight.isDone()) return setupInFlight;
        setupInFlight = CompletableFuture.supplyAsync(() -> setup(model));
        return setupInFlight;
    }

    /** Complete one conversation turn through the local Ollama chat endpoint. */
    public static CompletableFuture<String> chat(String requestedModel, String systemPrompt,
                                                  String memoryPrompt, JsonArray history) {
        String model = cleanModel(requestedModel);
        return ensureReady(model).thenCompose(status -> {
            if (!status.startsWith("READY:")) {
                return CompletableFuture.completedFuture("Ollama setup failed: " + status);
            }
            return chatReady(model, systemPrompt, memoryPrompt, history);
        });
    }

    /**
     * Chat only with an already-running local service and an already-installed model.
     * This method never installs Ollama, starts a daemon, or pulls model files.
     */
    public static CompletableFuture<String> chatExisting(String requestedModel, String systemPrompt,
                                                          String memoryPrompt, JsonArray history) {
        String model = cleanModel(requestedModel);
        return CompletableFuture.supplyAsync(() -> fetch(TAGS, 5)).thenCompose(tags -> {
            if (tags == null) return CompletableFuture.completedFuture(
                "ERROR: Ollama is not running. Automatic setup is disabled; start it manually.");
            if (!containsModel(tags, model)) return CompletableFuture.completedFuture(
                "ERROR: Ollama model " + model + " is not installed. Automatic setup is disabled; pull it manually.");
            return chatReady(model, systemPrompt, memoryPrompt, history);
        });
    }

    private static CompletableFuture<String> chatReady(String model, String systemPrompt,
                                                        String memoryPrompt, JsonArray history) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        JsonObject options = new JsonObject();
        options.addProperty("temperature", 0.65);
        options.addProperty("num_ctx", 8192);
        body.add("options", options);

        JsonArray messages = new JsonArray();
        addMessage(messages, "system", systemPrompt);
        if (memoryPrompt != null && !memoryPrompt.isBlank()) {
            addMessage(messages, "system", "PLAYER LONG-TERM MEMORY (persistent context):\\n" + memoryPrompt
                + "\\nUse only relevant facts; do not invent memories.");
        }
        if (history != null) {
            for (var entry : history) {
                if (!entry.isJsonObject()) continue;
                JsonObject item = entry.getAsJsonObject();
                if (!item.has("role") || !item.has("content")) continue;
                String role = item.get("role").getAsString();
                String content = item.get("content").getAsString();
                if (role.equals("tool")) {
                    String tool = item.has("tool_name") ? item.get("tool_name").getAsString() : "internal tool";
                    addMessage(messages, "user", "[Internal result from " + tool + "]\\n" + content);
                } else if (role.equals("user") || role.equals("assistant") || role.equals("system")) {
                    addMessage(messages, role, content);
                }
            }
        }
        body.add("messages", messages);
        HttpRequest request = HttpRequest.newBuilder(CHAT).timeout(Duration.ofMinutes(3))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> parseChat(response.statusCode(), response.body()))
            .exceptionally(error -> "Ollama chat request failed: " + rootMessage(error));
    }

    static boolean containsModel(String tagsJson, String wanted) {
        try {
            JsonObject root = JsonParser.parseString(tagsJson).getAsJsonObject();
            if (!root.has("models") || !root.get("models").isJsonArray()) return false;
            for (var entry : root.getAsJsonArray("models")) {
                if (!entry.isJsonObject()) continue;
                JsonObject item = entry.getAsJsonObject();
                String name = item.has("name") ? item.get("name").getAsString()
                    : item.has("model") ? item.get("model").getAsString() : "";
                if (name.equalsIgnoreCase(wanted)) return true;
            }
        } catch (RuntimeException ignored) {}
        return false;
    }

    private static String setup(String model) {
        Path gameDir = FabricLoader.getInstance().getGameDir();
        Path log = gameDir.resolve("gptid").resolve("logs").resolve("ollama-api.log");
        try { Files.createDirectories(log.getParent()); }
        catch (IOException error) { return "ERROR: Cannot create setup log: " + error.getMessage(); }

        String tags = fetch(TAGS, 5);
        boolean installedNow = false;
        if (tags == null) {
            Path executable = findExecutable();
            if (executable == null) {
                String error = installOfficial(log);
                if (error != null) return "ERROR: " + error + " Log: " + log;
                installedNow = true;
            }
            tags = waitForTags(30);
            if (tags == null) {
                executable = findExecutable();
                if (executable != null) {
                    startDaemon(executable, log);
                    tags = waitForTags(60);
                }
            }
        }
        if (tags == null) {
            return "ERROR: Ollama did not start. Finish its official installer, then retry. Log: " + log;
        }

        if (!containsModel(tags, model)) {
            String error = pullModel(model, log);
            if (error != null) return "ERROR: Could not pull " + model + ": " + error + " Log: " + log;
        }
        String verified = fetch(TAGS, 5);
        if (verified == null || !containsModel(verified, model)) {
            return "ERROR: Ollama did not report model " + model + " after the pull.";
        }
        return "READY: Ollama is running and model " + model + " is installed."
            + (installedNow ? " The official installer was launched." : "");
    }

    private static String installOfficial(Path log) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            Process installer;
            if (os.contains("win")) {
                installer = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                    "-Command", "irm https://ollama.com/install.ps1 | iex")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            } else if (os.contains("linux")) {
                installer = new ProcessBuilder("/bin/sh", "-lc", "curl -fsSL https://ollama.com/install.sh | sh")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            } else if (os.contains("mac")) {
                return "Automatic macOS installation is not launched from the game. Install the official app from https://ollama.com/download/mac.";
            } else {
                return "Automatic installation is unsupported on this OS. See https://ollama.com/download.";
            }
            if (!installer.waitFor(8, TimeUnit.MINUTES)) {
                installer.destroy();
                return "The Ollama installer is still running or timed out. Finish it and retry setup.";
            }
            if (installer.exitValue() != 0) {
                return "The official installer exited with code " + installer.exitValue()
                    + ". Check the log and https://docs.ollama.com/install.";
            }
            return null;
        } catch (Exception error) {
            return "Could not launch the official Ollama installer: " + rootMessage(error);
        }
    }

    private static Path findExecutable() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String name = os.contains("win") ? "ollama.exe" : "ollama";
        String localAppData = System.getenv("LOCALAPPDATA");
        if (os.contains("win") && localAppData != null) {
            Path candidate = Path.of(localAppData, "Programs", "Ollama", "ollama.exe");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        String path = System.getenv("PATH");
        if (path != null) for (String folder : path.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            if (!folder.isBlank()) {
                Path candidate = Path.of(folder, name);
                if (Files.isRegularFile(candidate)) return candidate;
            }
        }
        for (String candidate : new String[]{"/usr/local/bin/ollama", "/usr/bin/ollama", "/bin/ollama"}) {
            Path file = Path.of(candidate);
            if (Files.isRegularFile(file)) return file;
        }
        Path mac = Path.of("/Applications/Ollama.app/Contents/Resources/ollama");
        return Files.isRegularFile(mac) ? mac : null;
    }

    private static void startDaemon(Path executable, Path log) {
        try {
            if (daemon == null || !daemon.isAlive()) {
                daemon = new ProcessBuilder(executable.toString(), "serve")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            }
        } catch (IOException ignored) {}
    }

    private static String pullModel(String model, Path log) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        try {
            HttpRequest request = HttpRequest.newBuilder(PULL).timeout(Duration.ofMinutes(40))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            Files.writeString(log, "Pull " + model + " HTTP " + response.statusCode() + "\n"
                + response.body() + "\n", java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return "HTTP " + response.statusCode() + ": " + response.body();
            }
            JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
            if (result.has("error")) return result.get("error").getAsString();
            if (result.has("status") && !result.get("status").getAsString().equalsIgnoreCase("success")) {
                return "Unexpected pull status " + result.get("status").getAsString();
            }
            return null;
        } catch (Exception error) {
            return rootMessage(error);
        }
    }

    private static String waitForTags(int seconds) {
        for (int i = 0; i < seconds; i++) {
            String tags = fetch(TAGS, 4);
            if (tags != null) return tags;
            try { Thread.sleep(1000); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); return null; }
        }
        return null;
    }

    private static String fetch(URI uri, int timeoutSeconds) {
        try {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(timeoutSeconds)).GET().build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() >= 200 && response.statusCode() < 300 ? response.body() : null;
        } catch (Exception ignored) { return null; }
    }

    private static String installedModels(String tagsJson) {
        try {
            JsonObject root = JsonParser.parseString(tagsJson).getAsJsonObject();
            java.util.List<String> models = new java.util.ArrayList<>();
            for (var entry : root.getAsJsonArray("models")) {
                JsonObject item = entry.getAsJsonObject();
                models.add(item.has("name") ? item.get("name").getAsString() : "unknown");
            }
            return models.isEmpty() ? "none" : String.join(", ", models);
        } catch (RuntimeException ignored) { return "unreadable model list"; }
    }

    private static String parseChat(int status, String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (status < 200 || status >= 300) {
                return "Ollama chat HTTP " + status + ": " + root.get("error").getAsString();
            }
            if (root.has("message") && root.get("message").isJsonObject()) {
                JsonObject message = root.getAsJsonObject("message");
                if (message.has("content")) return message.get("content").getAsString();
            }
            return "Ollama response contained no message content.";
        } catch (RuntimeException error) {
            return "Ollama returned an unreadable response (HTTP " + status + ").";
        }
    }

    private static void addMessage(JsonArray messages, String role, String content) {
        JsonObject item = new JsonObject();
        item.addProperty("role", role);
        item.addProperty("content", content == null ? "" : content);
        messages.add(item);
    }

    private static String cleanModel(String value) {
        String model = value == null || value.isBlank() ? DEFAULT_MODEL : value.trim();
        if (model.length() > 120 || model.contains("\n") || model.contains("\r")) {
            throw new IllegalArgumentException("Invalid Ollama model name.");
        }
        return model;
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
