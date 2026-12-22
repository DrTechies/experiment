package dev.gptid;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import static org.junit.jupiter.api.Assertions.*;

class ChatGptEntityAssetsTest {
    @Test
    void skinIsAReadableVanilla64By64PlayerTexture() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_skin.png")) {
            assertNotNull(stream, "Generated ChatGPT player skin must be packaged.");
            BufferedImage skin = ImageIO.read(stream);
            assertNotNull(skin, "Generated player skin must be a valid PNG.");
            assertEquals(64, skin.getWidth());
            assertEquals(64, skin.getHeight());
        }
    }

    @Test
    void sourceFaceIsAReadableHighContrast16By16Texture() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_face.png")) {
            assertNotNull(stream, "Processed face artwork must be packaged.");
            BufferedImage face = ImageIO.read(stream);
            assertNotNull(face, "Face artwork must be a valid PNG.");
            assertEquals(16, face.getWidth());
            assertEquals(16, face.getHeight());
            java.util.Set<Integer> colors = new java.util.HashSet<>();
            for (int y = 0; y < face.getHeight(); y++) {
                for (int x = 0; x < face.getWidth(); x++) {
                    int rgb = face.getRGB(x, y) & 0x00FFFFFF;
                    colors.add(rgb);
                    assertTrue(rgb == 0x000000 || rgb == 0xFFFFFF,
                            "Sharpened face must contain only pure black and white pixels.");
                }
            }
            assertEquals(2, colors.size(), "Both black and white pixels must be present.");
        }
    }

    @Test
    void entityExposesTheDefaultAttributesFactory() throws Exception {
        // Full attribute construction requires Minecraft's runtime registry bootstrap.
        assertNotNull(ChatGptEntity.class.getDeclaredMethod("createAttributes"));
    }
}
