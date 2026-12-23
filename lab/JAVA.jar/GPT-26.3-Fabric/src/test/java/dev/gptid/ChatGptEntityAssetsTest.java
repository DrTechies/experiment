package dev.gptid;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class ChatGptEntityAssetsTest {
    @Test
    void geckoLib5ModelAndAnimationAreInTheirRuntimeLookupDirectories() {
        ClassLoader loader = getClass().getClassLoader();
        assertNotNull(loader.getResource("assets/gptid/geckolib/models/chatgpt.geo.json"),
            "GeckoLib 5 resolves geo models from geckolib/models.");
        assertNotNull(loader.getResource("assets/gptid/geckolib/animations/chatgpt.animation.json"),
            "GeckoLib 5 resolves animation files from geckolib/animations.");
        assertNull(loader.getResource("assets/gptid/models/chatgpt.geo.json"),
            "The obsolete pre-GeckoLib 5 model path must not be packaged.");
        assertNull(loader.getResource("assets/gptid/animations/chatgpt.animation.json"),
            "The obsolete pre-GeckoLib 5 animation path must not be packaged.");
    }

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
                0x23DACC, 0x082D36, 0x142B3A, 0x61F1E7, 0x000000, 0xFFFFFF);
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
    void sourceFaceIsTheExactUserSupplied8By8ImageMappedOneToOne() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/textures/entity/chatgpt_face.png")) {
            assertNotNull(stream);
            BufferedImage face = ImageIO.read(stream);
            assertNotNull(face);
            assertEquals(8, face.getWidth());
            assertEquals(8, face.getHeight());
            Set<Integer> colors = new HashSet<>();
            for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                int rgb = face.getRGB(x, y) & 0x00FFFFFF;
                assertTrue(rgb == 0x000000 || rgb == 0xFFFFFF);
                colors.add(rgb);
            }
            assertEquals(Set.of(0x000000, 0xFFFFFF), colors);

            try (InputStream skinStream = getClass().getClassLoader().getResourceAsStream(
                    "assets/gptid/textures/entity/chatgpt_skin.png")) {
                BufferedImage skin = ImageIO.read(skinStream);
                for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                    assertEquals(face.getRGB(x, y), skin.getRGB(8 + x, 8 + y),
                        "Head-front UV must preserve the uploaded 8x8 pixels exactly.");
                }
            }
        }
    }

    @Test
    void entityExposesTheDefaultAttributesFactory() throws Exception {
        assertNotNull(ChatGptEntity.class.getDeclaredMethod("createAttributes"));
    }
}
