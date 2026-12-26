package potato;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Unpacks the shader pack and the sample game that ship inside this jar. */
public final class Bundle implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Path game = FabricLoader.getInstance().getGameDir();
        unpack("Strawberry.zip", game.resolve("shaderpacks").resolve("Strawberry-AllInOne.zip"));
        unpack("StarCatch.psp", game.resolve("PlayStation5").resolve("Games").resolve("StarCatch.psp"));
    }

    private static void unpack(String name, Path target) {
        if (Files.exists(target)) return; // never overwrite the player's files
        try (InputStream in = Bundle.class.getResourceAsStream("/bundle/" + name)) {
            if (in == null) throw new IOException("missing from the jar");
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[Strawberry] Could not unpack " + name + ": " + e);
        }
    }
}
