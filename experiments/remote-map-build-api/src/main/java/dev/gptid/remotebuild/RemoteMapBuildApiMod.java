package dev.gptid.remotebuild;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RemoteMapBuildApiMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("remote_map_build_api");

    @Override
    public void onInitialize() {
        LOGGER.info("Remote Map Build API loaded: validated structure, pixel-map and minigame tools are ready.");
    }
}
