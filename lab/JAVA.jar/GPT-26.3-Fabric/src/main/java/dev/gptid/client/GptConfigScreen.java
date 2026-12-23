package dev.gptid.client;

import dev.gptid.GptConfig;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Tabbed YetAnotherConfigLib configuration screen. */
public final class GptConfigScreen {
    private GptConfigScreen() {}

    public static Screen create(Screen parent) {
        GptConfig config = GptConfig.current();

        ConfigCategory provider = ConfigCategory.createBuilder()
            .name(Component.literal("Provider"))
            .option(Option.<GptConfig.Provider>createBuilder()
                .name(Component.literal("AI provider"))
                .description(OptionDescription.of(Component.literal(
                    "Default is None. Select Ollama, an OpenAI-compatible endpoint, or llama.cpp.")))
                .binding(GptConfig.Provider.NONE, () -> config.provider, value -> config.provider = value)
                .controller(option -> EnumControllerBuilder.create(option).enumClass(GptConfig.Provider.class))
                .build())
            .option(Option.<Boolean>createBuilder()
                .name(Component.literal("Allow remote endpoint"))
                .description(OptionDescription.of(Component.literal(
                    "Required to send prompts to a network endpoint. Remote providers may charge your account; GPT Dimension does not process payments.")))
                .binding(false, () -> config.allowRemoteProvider, value -> config.allowRemoteProvider = value)
                .controller(BooleanControllerBuilder::create)
                .build())
            .build();

        ConfigCategory connection = ConfigCategory.createBuilder()
            .name(Component.literal("Connection"))
            .option(Option.<String>createBuilder()
                .name(Component.literal("Model"))
                .description(OptionDescription.of(Component.literal("Model tag for Ollama or model ID for an OpenAI-compatible endpoint.")))
                .binding("qwen2.5:0.5b", () -> config.model, value -> config.model = value)
                .controller(StringControllerBuilder::create)
                .build())
            .option(Option.<String>createBuilder()
                .name(Component.literal("Planner model (optional)"))
                .description(OptionDescription.of(Component.literal("Leave empty to use the same model for planning and execution.")))
                .binding("", () -> config.plannerModel, value -> config.plannerModel = value)
                .controller(StringControllerBuilder::create)
                .build())
            .option(Option.<String>createBuilder()
                .name(Component.literal("API base URL"))
                .description(OptionDescription.of(Component.literal("OpenAI-compatible URL, for example https://api.example.com/v1. The API key is never shown in logs.")))
                .binding("http://127.0.0.1:1234/v1", () -> config.endpoint, value -> config.endpoint = value)
                .controller(StringControllerBuilder::create)
                .build())
            .option(Option.<String>createBuilder()
                .name(Component.literal("API key"))
                .description(OptionDescription.of(Component.literal("Optional secret key. Stored locally in config/gptid.json; only sent to the selected endpoint.")))
                .binding("", () -> config.apiKey, value -> config.apiKey = value)
                .controller(StringControllerBuilder::create)
                .build())
            .build();

        ConfigCategory local = ConfigCategory.createBuilder()
            .name(Component.literal("Local runtime"))
            .option(Option.<String>createBuilder()
                .name(Component.literal("llama.cpp server executable"))
                .description(OptionDescription.of(Component.literal("Full path to llama-server / llama-server.exe. Leave blank unless llama.cpp is selected.")))
                .binding("", () -> config.llamaCppExecutable, value -> config.llamaCppExecutable = value)
                .controller(StringControllerBuilder::create)
                .build())
            .option(Option.<String>createBuilder()
                .name(Component.literal("llama.cpp model file"))
                .description(OptionDescription.of(Component.literal("Full path to a local GGUF model file.")))
                .binding("", () -> config.llamaCppModelPath, value -> config.llamaCppModelPath = value)
                .controller(StringControllerBuilder::create)
                .build())
            .option(Option.<Integer>createBuilder()
                .name(Component.literal("llama.cpp port"))
                .binding(8080, () -> config.llamaCppPort, value -> config.llamaCppPort = value)
                .controller(option -> IntegerSliderControllerBuilder.create(option).range(1024, 65535).step(1))
                .build())
            .option(Option.<Boolean>createBuilder()
                .name(Component.literal("Automatically set up Ollama"))
                .description(OptionDescription.of(Component.literal("Only applies after Ollama is selected. If disabled, an existing Ollama service/model is required.")))
                .binding(true, () -> config.autoSetupOllama, value -> config.autoSetupOllama = value)
                .controller(BooleanControllerBuilder::create)
                .build())
            .build();

        ConfigCategory planning = ConfigCategory.createBuilder()
            .name(Component.literal("Planning"))
            .option(Option.<Boolean>createBuilder()
                .name(Component.literal("Use separate planning chat"))
                .description(OptionDescription.of(Component.literal(
                    "Creates a private, separate planning transcript. The planner returns a compact action plan, not hidden chain-of-thought or a player-facing answer.")))
                .binding(true, () -> config.planningEnabled, value -> config.planningEnabled = value)
                .controller(BooleanControllerBuilder::create)
                .build())
            .build();

        return YetAnotherConfigLib.createBuilder()
            .title(Component.literal("GPT Dimension Settings"))
            .category(provider)
            .category(connection)
            .category(local)
            .category(planning)
            .save(config::save)
            .build()
            .generateScreen(parent);
    }
}
