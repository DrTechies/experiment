package dev.gptid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Checks/starts Ollama, launches its official installer when absent, then pulls the configured model. */
public final class OllamaManager {
    public static final String MODEL = "qwen2.5:0.5b";
    private static final URI TAGS = URI.create("http://127.0.0.1:11434/api/tags");
    private static final URI PULL = URI.create("http://127.0.0.1:11434/api/pull");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static CompletableFuture<SetupResult> runningSetup;
    private static Process serverProcess;

    public record SetupResult(boolean ready, boolean runtimeAvailable, boolean modelAvailable, String message) {}

    private OllamaManager() {}

    public static synchronized CompletableFuture<SetupResult> ensureReady(Path gameDirectory) {
        if (runningSetup != null && !runningSetup.isDone()) return runningSetup;
        runningSetup = CompletableFuture.supplyAsync(() -> setupBlocking(gameDirectory));
        return runningSetup;
    }

    public static CompletableFuture<SetupResult> inspect() {
        return CompletableFuture.supplyAsync(() -> {
            String tags = fetchTags();
            if (tags == null) return new SetupResult(false, findExecutable() != null, false,
                "Ollama API is not responding at http://127.0.0.1:11434.");
            boolean present = containsModel(tags, MODEL);
            return new SetupResult(present, true, present, present
                ? "Ollama is running and " + MODEL + " is installed."
                : "Ollama is running, but " + MODEL + " is not installed.");
        });
    }

    static boolean containsModel(String json, String wanted) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("models") || !root.get("models").isJsonArray()) return false;
            for (var entry : root.getAsJsonArray("models")) {
                if (!entry.isJsonObject()) continue;
                JsonObject model = entry.getAsJsonObject();
                String name = model.has("name") ? model.get("name").getAsString()
                    : model.has("model") ? model.get("model").getAsString() : "";
                if (name.equalsIgnoreCase(wanted)) return true;
            }
        } catch (RuntimeException ignored) {}
        return false;
    }

    private static SetupResult setupBlocking(Path gameDirectory) {
        Path log = gameDirectory.resolve("gptid").resolve("logs").resolve("ollama-setup.log");
        try { Files.createDirectories(log.getParent()); }
        catch (IOException error) {
            return new SetupResult(false, false, false, "Cannot create Ollama setup log: " + error.getMessage());
        }

        String tags = fetchTags();
        boolean installedNow = false;
        if (tags == null) {
            Path executable = findExecutable();
            if (executable == null) {
                String error = launchOfficialInstaller(log);
                if (error != null) return new SetupResult(false, false, false, error + " Log: " + log);
                installedNow = true;
            }
            tags = waitForTags(30);
            if (tags == null) {
                executable = findExecutable();
                if (executable != null) {
                    startServer(executable, log);
                    tags = waitForTags(60);
                }
            }
        }
        if (tags == null) return new SetupResult(false, false, false,
            "Ollama did not start. Finish its official installer if it opened, then retry /gptid ollama setup. Log: " + log);

        if (!containsModel(tags, MODEL)) {
            try { pullModel(log); }
            catch (Exception error) {
                return new SetupResult(false, true, false,
                    "Ollama is running, but pulling " + MODEL + " failed: " + rootMessage(error) + ". Log: " + log);
            }
        }
        String verified = fetchTags();
        boolean ready = verified != null && containsModel(verified, MODEL);
        if (!ready) return new SetupResult(false, true, false,
            "The pull finished, but " + MODEL + " is not listed yet. Retry /gptid ollama setup.");
        return new SetupResult(true, true, true,
            "Ollama is ready; " + MODEL + " is installed locally."
                + (installedNow ? " The official installer was launched automatically." : ""));
    }

    private static String launchOfficialInstaller(Path log) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            Process installer;
            if (os.contains("win")) {
                installer = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                    "-Command", "irm https://ollama.com/install.ps1 | iex")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            } else if (os.contains("linux")) {
                installer = new ProcessBuilder("/bin/sh", "-lc",
                    "curl -fsSL https://ollama.com/install.sh | sh")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            } else if (os.contains("mac")) {
                return "Install the official Ollama app from https://ollama.com/download/mac, then retry /gptid ollama setup.";
            } else {
                return "Automatic installation is unavailable on this operating system. See https://ollama.com/download.";
            }
            if (!installer.waitFor(8, TimeUnit.MINUTES)) {
                installer.destroy();
                return "The Ollama installer is still running or took too long. Finish it, then retry /gptid ollama setup.";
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
        String appData = System.getenv("LOCALAPPDATA");
        if (os.contains("win") && appData != null) {
            Path candidate = Path.of(appData, "Programs", "Ollama", "ollama.exe");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        String path = System.getenv("PATH");
        if (path != null) {
            for (String folder : path.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
                if (folder.isBlank()) continue;
                Path candidate = Path.of(folder, name);
                if (Files.isRegularFile(candidate)) return candidate;
            }
        }
        for (String candidate : new String[]{"/usr/local/bin/ollama", "/usr/bin/ollama", "/bin/ollama"}) {
            Path pathCandidate = Path.of(candidate);
            if (Files.isRegularFile(pathCandidate)) return pathCandidate;
        }
        Path mac = Path.of("/Applications/Ollama.app/Contents/Resources/ollama");
        return Files.isRegularFile(mac) ? mac : null;
    }

    private static void startServer(Path executable, Path log) {
        try {
            if (serverProcess == null || !serverProcess.isAlive()) {
                serverProcess = new ProcessBuilder(executable.toString(), "serve")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
            }
        } catch (IOException ignored) {}
    }

    private static String waitForTags(int seconds) {
        for (int i = 0; i < seconds; i++) {
            String tags = fetchTags();
            if (tags != null) return tags;
            try { Thread.sleep(1000); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); return null; }
        }
        return null;
    }

    private static String fetchTags() {
        try {
            HttpRequest request = HttpRequest.newBuilder(TAGS).timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() >= 200 && response.statusCode() < 300 ? response.body() : null;
        } catch (Exception ignored) { return null; }
    }

    private static void pullModel(Path log) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", MODEL);
        body.addProperty("stream", false);
        HttpRequest request = HttpRequest.newBuilder(PULL).timeout(Duration.ofMinutes(35))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        Files.writeString(log, "Pull " + MODEL + " HTTP " + response.statusCode() + System.lineSeparator()
            + response.body() + System.lineSeparator(),
            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Ollama /api/pull returned HTTP " + response.statusCode() + ": " + response.body());
        }
        JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
        if (result.has("error")) throw new IOException(result.get("error").getAsString());
        if (result.has("status") && !result.get("status").getAsString().equalsIgnoreCase("success")) {
            throw new IOException("Unexpected pull status: " + result.get("status").getAsString());
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
