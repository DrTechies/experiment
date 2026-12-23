package dev.gptid.ollamaapi;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OllamaApiMod implements ModInitializer {
    public static final String MOD_ID = "ollama_api";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Ollama API loaded. The local Ollama runtime will only be installed or started when the player selects Ollama.");
    }
}
