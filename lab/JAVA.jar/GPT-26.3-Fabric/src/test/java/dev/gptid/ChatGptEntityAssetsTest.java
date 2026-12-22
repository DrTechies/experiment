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
    void sourceFaceIsAReadableProcessed32By32Texture() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_face.png")) {
            assertNotNull(stream, "Processed face artwork must be packaged.");
            BufferedImage face = ImageIO.read(stream);
            assertNotNull(face, "Face artwork must be a valid PNG.");
            assertEquals(32, face.getWidth());
            assertEquals(32, face.getHeight());
        }
    }

    @Test
    void entityExposesTheDefaultAttributesFactory() throws Exception {
        // Full attribute construction requires Minecraft's runtime registry bootstrap.
        assertNotNull(ChatGptEntity.class.getDeclaredMethod("createAttributes"));
    }
}
