package dev.gptid;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** User-editable provider settings. API keys are kept only in the local config file. */
public final class GptConfig {
    public enum Provider {
        NONE, OLLAMA, OPENAI_COMPATIBLE, LLAMA_CPP
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile GptConfig CURRENT = new GptConfig();

    public Provider provider = Provider.NONE;
    public String model = "qwen2.5:0.5b";
    public String plannerModel = "";
    public String endpoint = "http://127.0.0.1:1234/v1";
    public String apiKey = "";
    public String llamaCppExecutable = "";
    public String llamaCppModelPath = "";
    public int llamaCppPort = 8080;
    public boolean planningEnabled = true;
    public boolean autoSetupOllama = true;
    public boolean allowRemoteProvider = false;

    private GptConfig() {}

    public static GptConfig current() {
        return CURRENT;
    }

    public static synchronized void load() {
        Path file = configPath();
        if (!Files.isRegularFile(file)) {
            CURRENT = new GptConfig();
            return;
        }
        try {
            JsonObject json = JsonParser.parseString(
                Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            GptConfig config = new GptConfig();
            if (json.has("provider")) {
                try { config.provider = Provider.valueOf(json.get("provider").getAsString()); }
                catch (RuntimeException ignored) { config.provider = Provider.NONE; }
            }
            config.model = string(json, "model", config.model);
            config.plannerModel = string(json, "plannerModel", config.plannerModel);
            config.endpoint = string(json, "endpoint", config.endpoint);
            config.apiKey = string(json, "apiKey", config.apiKey);
            config.llamaCppExecutable = string(json, "llamaCppExecutable", config.llamaCppExecutable);
            config.llamaCppModelPath = string(json, "llamaCppModelPath", config.llamaCppModelPath);
            config.llamaCppPort = integer(json, "llamaCppPort", config.llamaCppPort, 1024, 65535);
            config.planningEnabled = bool(json, "planningEnabled", config.planningEnabled);
            config.autoSetupOllama = bool(json, "autoSetupOllama", config.autoSetupOllama);
            config.allowRemoteProvider = bool(json, "allowRemoteProvider", config.allowRemoteProvider);
            CURRENT = config;
        } catch (Exception error) {
            Path backup = file.resolveSibling("gptid-corrupt.json.bak");
            try { Files.copy(file, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
            catch (Exception ignored) {}
            CURRENT = new GptConfig();
        }
    }

    public synchronized void save() {
        Path file = configPath();
        JsonObject json = new JsonObject();
        json.addProperty("provider", provider.name());
        json.addProperty("model", clean(model, "qwen2.5:0.5b"));
        json.addProperty("plannerModel", clean(plannerModel, ""));
        json.addProperty("endpoint", clean(endpoint, ""));
        json.addProperty("apiKey", clean(apiKey, ""));
        json.addProperty("llamaCppExecutable", clean(llamaCppExecutable, ""));
        json.addProperty("llamaCppModelPath", clean(llamaCppModelPath, ""));
        json.addProperty("llamaCppPort", Math.max(1024, Math.min(65535, llamaCppPort)));
        json.addProperty("planningEnabled", planningEnabled);
        json.addProperty("autoSetupOllama", autoSetupOllama);
        json.addProperty("allowRemoteProvider", allowRemoteProvider);
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, GSON.toJson(json), StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception error) {
            throw new IllegalStateException("Could not save GPT Dimension provider configuration.", error);
        }
    }

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("gptid.json");
    }

    public static String selectedModel(boolean planner) {
        GptConfig config = current();
        if (planner && config.plannerModel != null && !config.plannerModel.isBlank()) {
            return config.plannerModel.trim();
        }
        return config.model == null || config.model.isBlank() ? "qwen2.5:0.5b" : config.model.trim();
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive()
            ? json.get(key).getAsString() : fallback;
    }

    private static int integer(JsonObject json, String key, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, json.get(key).getAsInt())); }
        catch (Exception ignored) { return fallback; }
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        try { return json.get(key).getAsBoolean(); }
        catch (Exception ignored) { return fallback; }
    }

    private static String clean(String value, String fallback) {
        if (value == null) return fallback;
        String result = value.trim();
        return result.length() > 2048 ? result.substring(0, 2048) : result;
    }
}
