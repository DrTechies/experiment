package dev.gptid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GptPortalFramePatternTest {
    @Test
    void acceptsTheSpecifiedFourByFiveCheckerboardFrameAroundTwoByThreeOpening() {
        boolean[][] black = {
            { true,  false, true,  false },
            { false, true,  false, true  },
            { true,  false, false, false },
            { false, false, false, true  },
            { true,  false, true,  false }
        };
        assertTrue(GptPortalService.matchesCheckerFramePattern(black));
        assertTrue(GptPortalService.isValidFrameSize(2, 3));
    }

    @Test
    void rejectsWrongFrameColorsAndWrongDimensions() {
        boolean[][] wrongColor = {
            { true,  false, true,  false },
            { false, true,  false, true  },
            { true,  false, false, false },
            { false, false, false, true  },
            { true,  false, false, false }
        };
        assertFalse(GptPortalService.matchesCheckerFramePattern(wrongColor));
        assertFalse(GptPortalService.matchesCheckerFramePattern(new boolean[4][4]));
        assertFalse(GptPortalService.isValidFrameSize(3, 2));
    }
}
