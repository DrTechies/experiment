package dev.gptid;

import java.util.Base64;

/** Embedded, deterministic appearance assets for the ChatGPT entity. */
public final class ChatGptEntityAppearance {
    private ChatGptEntityAppearance() {}

    public static final String DISPLAY_NAME = "ChatGPT";
    public static final int FACE_TEXTURE_WIDTH = 32;
    public static final int FACE_TEXTURE_HEIGHT = 32;
    public static final int BODY_RGB = 0xFFFFFF;
    public static final int OUTLINE_RGB = 0x000000;

    /*
     * Original user-provided 1200x1200 logo, reduced to 16x16, sharpened,
     * enlarged 2x with nearest-neighbour sampling, and sharpened again.
     * PNG bytes are embedded here so the front-face asset ships in the class.
     */
    private static final String FACE_PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAIAAAD8GO2jAAABCGlDQ1BJQ0MgUHJvZmlsZQAAeJxjYGA8wQAELAYMDLl5JUVB7k4K" +
        "EZFRCuwPGBiBEAwSk4sLGHADoKpv1yBqL+viUYcLcKakFicD6Q9ArFIEtBxopAiQLZIOYWuA2EkQtg2IXV5SUAJkB4DYRSFBzkB2" +
        "CpCtkY7ETkJiJxcUgdT3ANk2uTmlyQh3M/Ck5oUGA2kOIJZhKGYIYnBncAL5H6IkfxEDg8VXBgbmCQixpJkMDNtbGRgkbiHEVBYw" +
        "MPC3MDBsO48QQ4RJQWJRIliIBYiZ0tIYGD4tZ2DgjWRgEL7AwMAVDQsIHG5TALvNnSEfCNMZchhSgSKeDHkMyQx6QJYRgwGDIYMZ" +
        "AKbWPz9HbOBQAAADhElEQVR4nLVWv0vrUBS+SZ62TZpSo6VKE2N/uFikPJ/ugqWoU8HBTXFwUxAX/wERBBEnHURw8j/QRRAHEcTJ" +
        "NaD9FalVSMWmsUlafUMe19vkxueD5zddvnNyzvlyzrkJ8f7+Dr4T5LdG/3uCjY2No6MjAkE6nU4kEl9P8ONzczwe7+/vRxlBEEjy" +
        "X3S/uyCbza6urjp9AADBYBAbp1wuO+O41jIwMGCrHcLn82H53t7eLymo1+twtFCepulUKuXkC4VCs9m0+HK5fHFxgVoxPaBpGlsg" +
        "x3EdHR1O/vb2Vtd1KKLVaqHWtgQEQfj9flVVAQAzMzO5XA7yAICbm5v7+/upqSkAwNzcnNfrFUXx5eVlc3PT0gQ90d1q64Hf7+d5" +
        "3jqrqlqv11Hr09NTpVKxzgzDsCzb09MTDoexcu0KJicno9EoQRCSJFn5M5kMbNr8/DxFURMTE7DGq6srTdMODg66u7udVWMSRKNR" +
        "nudrtRo06LreppS0a202m6qqYruCgnB7d2NjYwCA6+traJ2enjYMwzRNiqIeHx9lWa5Wqx+BCAKe0Tium8wwjJPUdb1QKHg8Ho7j" +
        "OI77vPaPbNipR5lkMplKpVBrOBT+9fOX5bO8vJzNZtGn9vf319bWXPcAW4SmaShjGAYMJ4qircORSMQ0zTYFu7u7JycnKLO0tLS1" +
        "tWUxIyMjXV1dqILBwcGhoaGvqP+joFAo2OZBlmXYN4IgOjs7UStN0/B6+BwEqs5tEuLxeCgUUhRF13VRFFmWteRaPuPj4wCA8/Nz" +
        "WxzL+qUeKIpC07QgCK1Wyzn4toW3AZMA3YyFhYVqtXp8fBwMBpPJJLQuLi7CNvp8PvRlAgDW19dlWXZNgCIQCJimaRiGdQNCvL29" +
        "wTNJkrBDJEkyDCPL8sdF6ewBymxvbzMMI0mSpml7e3sAgMPDQ0EQ0uk09EwkErFY7PT0FAAwPDxcKpXQDf+LgkqlEggEarVao9Gw" +
        "mHA4HAqFUB+WZeHal0ql5+fnthDo/MqyDMuXJOns7Mw53aOjozzPu029E20K8vk8RVHWORaLeTwepybTNBVFwcptNBper9fOumV2" +
        "Pt/X1wdwG7uzs7OysuIWB/NX8fDwgC3w9fUVyxeLxXw+jzUBbJOtD5lTRCaTiUQi6LZfXl4Wi8XZ2Vm36PgEbri7u0PHHwCQy+U+" +
        "qd0C4az0/+Lb/65/A3rotoJiwsVsAAAAAElFTkSuQmCC";

    /** Returns a fresh copy of the embedded 32x32 PNG texture. */
    public static byte[] facePng() {
        return Base64.getDecoder().decode(FACE_PNG_BASE64);
    }

    /** Resource path used by the entity renderer for the front face. */
    public static String faceTextureResource() {
        return "gptid:textures/entity/chatgpt_face.png";
    }

    /** The entity's cuboid dimensions in model pixels: head, body, arms, legs. */
    public static int[][] modelCuboids() {
        return new int[][] { {8, 8, 8}, {8, 12, 4}, {4, 12, 4}, {4, 12, 4} };
    }
}
