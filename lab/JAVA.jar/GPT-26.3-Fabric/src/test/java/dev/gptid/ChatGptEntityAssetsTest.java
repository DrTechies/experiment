package dev.gptid;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class ChatGptEntityAssetsTest {
    private static final Set<Integer> FACE_PALETTE = Set.of(
        0x080C13, 0x1B2735, 0x354B5E, 0xE8F3F7, 0x23DACC, 0x082D36
    );

    @Test
    void skinIsAReadable64By64MascotTextureRatherThanTheVanillaSteveSkin() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_skin.png")) {
            assertNotNull(stream);
            BufferedImage skin = ImageIO.read(stream);
            assertNotNull(skin);
            assertEquals(64, skin.getWidth());
            assertEquals(64, skin.getHeight());
            Set<Integer> colors = new HashSet<>();
            Set<Integer> allowed = Set.of(0x080C13, 0x1B2735, 0x354B5E, 0xE8F3F7,
                0x23DACC, 0x082D36, 0x142B3A, 0x61F1E7);
            for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
                int argb = skin.getRGB(x, y);
                int alpha = (argb >>> 24) & 0xFF;
                int rgb = argb & 0x00FFFFFF;
                assertTrue(alpha == 0 || alpha == 255);
                if (alpha == 255) {
                    assertTrue(allowed.contains(rgb), "Unexpected non-mascot skin color: " + Integer.toHexString(rgb));
                    colors.add(rgb);
                }
            }
            assertTrue(colors.contains(0x080C13));
            assertTrue(colors.contains(0x23DACC));
            assertTrue(colors.contains(0xE8F3F7));
        }
    }

    @Test
    void sourceFaceIsAReadable16By16TealRobotMascot() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_face.png")) {
            assertNotNull(stream);
            BufferedImage face = ImageIO.read(stream);
            assertNotNull(face);
            assertEquals(16, face.getWidth());
            assertEquals(16, face.getHeight());
            Set<Integer> colors = new HashSet<>();
            for (int y = 0; y < face.getHeight(); y++) for (int x = 0; x < face.getWidth(); x++) {
                colors.add(face.getRGB(x, y) & 0x00FFFFFF);
            }
            assertEquals(FACE_PALETTE, colors);
        }
    }

    @Test
    void entityExposesTheDefaultAttributesFactory() throws Exception {
        assertNotNull(ChatGptEntity.class.getDeclaredMethod("createAttributes"));
    }
}
