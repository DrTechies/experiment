package potato;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** On first launch, builds the Strawberry-HD resource pack from the player's own game files. */
public final class HdTextures implements ClientModInitializer {
    private static volatile String message;

    @Override
    public void onInitializeClient() {
        Thread worker = new Thread(HdTextures::generate, "strawberry-textures");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (message != null && client.player != null) {
                client.player.sendSystemMessage(Component.literal(message));
                message = null;
            }
        });
    }

    private static void generate() {
        try {
            FabricLoader loader = FabricLoader.getInstance();
            Path pack = loader.getGameDir().resolve("resourcepacks").resolve("Strawberry-HD");
            if (Files.exists(pack.resolve("pack.mcmeta"))) return; // already made; delete the folder to redo
            ModContainer game = loader.getModContainer("minecraft").orElseThrow();
            Path blocks = game.findPath("assets/minecraft/textures/block").orElseThrow();
            Path out = pack.resolve("assets/minecraft/textures/block");
            Files.createDirectories(out);

            int size = size(loader.getConfigDir().resolve("strawberry_textures.properties"));
            List<Path> files;
            try (Stream<Path> list = Files.list(blocks)) {
                files = list.filter(p -> p.getFileName().toString().endsWith(".png")).toList();
            }
            int made = 0;
            for (Path file : files) {
                String name = file.getFileName().toString();
                // animated textures and crack stages stay as they are
                if (name.startsWith("destroy_stage") || Files.exists(file.resolveSibling(name + ".mcmeta"))) continue;
                try (InputStream in = Files.newInputStream(file)) {
                    BufferedImage source = ImageIO.read(in);
                    if (source == null || source.getWidth() != source.getHeight() || source.getWidth() >= size) continue;
                    String plain = name.substring(0, name.length() - 4);
                    ImageIO.write(Detail.enhance(source, plain, size), "png", out.resolve(name).toFile());
                    made++;
                }
            }

            // written last, so a half-finished pack is redone next launch
            Path version = game.findPath("version.json").orElseThrow();
            String json = Files.readString(version);
            String format = "[" + number(json, "resource_major") + "," + number(json, "resource_minor") + "]";
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Strawberry HD textures\","
                    + "\"min_format\":" + format + ",\"max_format\":" + format + "}}");
            message = "Strawberry: " + made + " HD textures ready. Turn on Strawberry-HD in Options > Resource Packs.";
        } catch (Exception e) {
            System.err.println("[Strawberry] HD textures failed: " + e);
            message = "Strawberry: HD textures failed, see latest.log";
        }
    }

    private static int number(String json, String key) throws IOException {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)").matcher(json);
        if (!m.find()) throw new IOException("version.json has no " + key);
        return Integer.parseInt(m.group(1));
    }

    private static int size(Path config) throws IOException {
        if (!Files.exists(config)) {
            Files.writeString(config, "# 64, 128 or 256. Delete resourcepacks/Strawberry-HD after changing.\nsize=256\n");
        }
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(config)) {
            p.load(in);
        }
        String value = p.getProperty("size", "256").trim();
        return value.equals("64") ? 64 : value.equals("128") ? 128 : 256;
    }
}
