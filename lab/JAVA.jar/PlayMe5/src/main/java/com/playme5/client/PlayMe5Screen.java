package com.playme5.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class PlayMe5Screen extends Screen {
    private static final AtomicInteger TEXTURE_IDS = new AtomicInteger();
    private static final int MAX_VISIBLE_GAMES = 9;

    private final boolean seatedMode;
    private final Map<String, CoverTexture> covers = new HashMap<>();
    private List<GameLibrary.GameEntry> games = List.of();
    private int selected;
    private int refreshTicks;
    private String status = "ARROWS  MOVE     ENTER  SELECT     ESC  BACK";

    public PlayMe5Screen(boolean seatedMode) {
        super(Component.literal("PlayMe5"));
        this.seatedMode = seatedMode;
    }

    @Override
    protected void init() {
        super.init();
        refreshLibrary(true);
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTicks >= 100) {
            refreshTicks = 0;
            refreshLibrary(false);
        }
    }

    private void refreshLibrary(boolean force) {
        List<GameLibrary.GameEntry> next = GameLibrary.scan();
        String oldSelection = selectedGame() == null ? "" : selectedGame().key();
        boolean changed = force || !sameLibrary(games, next);
        if (!changed) {
            return;
        }

        releaseCovers();
        games = next;
        selected = 0;
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).key().equals(oldSelection)) {
                selected = i;
                break;
            }
        }
        loadCovers();
    }

    private static boolean sameLibrary(List<GameLibrary.GameEntry> a, List<GameLibrary.GameEntry> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).key().equals(b.get(i).key())) {
                return false;
            }
        }
        return true;
    }

    private GameLibrary.GameEntry selectedGame() {
        return games.isEmpty() ? null : games.get(Math.max(0, Math.min(selected, games.size() - 1)));
    }

    private void loadCovers() {
        if (this.minecraft == null) {
            return;
        }
        for (GameLibrary.GameEntry game : games) {
            byte[] bytes = game.thumbnail();
            if (bytes.length == 0) {
                continue;
            }
            NativeImage image = null;
            try {
                image = NativeImage.read(bytes);
                int width = image.getWidth();
                int height = image.getHeight();
                if (width < 1 || height < 1 || width > 4096 || height > 4096
                        || (long) width * height > 8_000_000L) {
                    image.close();
                    continue;
                }

                int idNumber = TEXTURE_IDS.incrementAndGet();
                Identifier textureId = Identifier.fromNamespaceAndPath(
                        "playme5", "game_cover_" + idNumber
                );
                DynamicTexture texture = new DynamicTexture(() -> "PlayMe5 cover " + game.title(), image);
                image = null; // DynamicTexture owns the NativeImage after construction.
                this.minecraft.getTextureManager().register(textureId, texture);
                covers.put(game.key(), new CoverTexture(textureId, width, height));
            } catch (IOException | RuntimeException exception) {
                if (image != null) {
                    image.close();
                }
            }
        }
    }

    private void releaseCovers() {
        if (this.minecraft != null) {
            for (CoverTexture cover : covers.values()) {
                this.minecraft.getTextureManager().release(cover.identifier());
            }
        }
        covers.clear();
    }

    @Override
    public void removed() {
        releaseCovers();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDown()
                && (event.key() == InputConstants.KEY_G || event.key() == InputConstants.KEY_E)) {
            this.minecraft.setScreenAndShow(null);
            return true;
        }

        if (event.isEscape()) {
            this.minecraft.setScreenAndShow(null);
            return true;
        }

        if (event.isLeft() || event.isUp()) {
            moveSelection(-1);
            return true;
        }
        if (event.isRight() || event.isDown()) {
            moveSelection(1);
            return true;
        }
        if (event.isConfirmation()) {
            GameLibrary.GameEntry game = selectedGame();
            if (game == null) {
                status = "NO GAMES FOUND  •  ADD A .PSP PACKAGE TO THE GAMES FOLDER";
            } else if (!game.hasCompiledGame()) {
                status = "THIS PACKAGE DOES NOT CONTAIN A COMPILED .G GAME FILE";
            } else {
                status = game.title().toUpperCase() + " SELECTED  •  GAME RUNTIME NOT CONNECTED";
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void moveSelection(int delta) {
        if (games.isEmpty()) {
            return;
        }
        selected = Math.floorMod(selected + delta, games.size());
        status = "SELECTED  •  " + selectedGame().title().toUpperCase();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int w = this.width;
        int h = this.height;
        drawBackground(graphics, w, h);
        drawTopBar(graphics, w);
        drawGameRail(graphics, w);
        drawFeaturedGame(graphics, w, h);
        drawBottomCards(graphics, w, h);
        drawFooter(graphics, w, h);
    }

    private void drawBackground(GuiGraphicsExtractor graphics, int w, int h) {
        graphics.fillGradient(0, 0, w, h, 0xFF06233D, 0xFF020B18);
        graphics.fillGradient(w / 3, 0, w, h, 0x26006FB8, 0x00001830);
        graphics.fillGradient(w / 2, h / 5, w, h * 4 / 5, 0x1800B5F0, 0x00001830);
        for (int i = 0; i < 8; i++) {
            int x = w * 58 / 100 + i * Math.max(1, w / 90);
            int y = h * 34 / 100 + (i % 3) * 7;
            graphics.fill(x, y, x + 1, y + 1, 0x5599DFFF);
        }
        graphics.fill(0, 0, w, 1, 0x554EA6CE);
    }

    private void drawTopBar(GuiGraphicsExtractor graphics, int w) {
        graphics.text(this.font, Component.literal("Games"), 22, 13, 0xFFFFFFFF);
        graphics.text(this.font, Component.literal("Media"), 75, 13, 0xFF99B8CF);
        graphics.fill(21, 30, 55, 31, 0xFF63C9FF);

        graphics.text(this.font, Component.literal("⌕"), w - 114, 11, 0xFFD5E9F8);
        graphics.text(this.font, Component.literal("⚙"), w - 88, 11, 0xFFD5E9F8);
        graphics.text(this.font, Component.literal("●"), w - 57, 12, 0xFF75C8F4);
        graphics.text(this.font, Component.literal("PLAYME5"), w - 51, 25, 0xFFB6CADA);
    }

    private void drawGameRail(GuiGraphicsExtractor graphics, int w) {
        int railY = 48;
        int slot = 61;
        int visible = Math.min(MAX_VISIBLE_GAMES, Math.max(1, (w - 46) / slot));
        int start = Math.max(0, Math.min(selected - visible / 2, games.size() - visible));
        int x = 22;

        if (games.isEmpty()) {
            graphics.fill(x, railY, x + 50, railY + 50, 0xCC102A42);
            graphics.outline(x, railY, 50, 50, 0x8878BDE1);
            graphics.centeredText(this.font, Component.literal("+"), x + 25, railY + 17, 0xFFD8F1FF);
            graphics.text(this.font, Component.literal("Add games in your Games folder"), x + 62, railY + 20, 0xFFB6CADD);
            return;
        }

        for (int i = start; i < games.size() && i < start + visible; i++) {
            boolean active = i == selected;
            int size = active ? 54 : 44;
            int y = railY + (54 - size);
            if (active) {
                graphics.fill(x - 3, railY - 3, x + size + 3, railY + size + 3, 0xFFB9E8FF);
                graphics.fill(x - 1, railY - 1, x + size + 1, railY + size + 1, 0xFF071B2D);
            } else {
                graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0x774A7691);
            }
            drawCover(graphics, games.get(i), x, y, size, size);
            x += slot;
        }

        GameLibrary.GameEntry current = selectedGame();
        if (current != null) {
            graphics.text(this.font, Component.literal(current.title()), 23, railY + 61, 0xFFEAF6FF);
        }
    }

    private void drawFeaturedGame(GuiGraphicsExtractor graphics, int w, int h) {
        int top = Math.max(132, h * 35 / 100);
        int bottom = h - 74;
        int left = 25;
        GameLibrary.GameEntry game = selectedGame();

        graphics.text(this.font, Component.literal("GAME LIBRARY  /  PLAYME5"), left, top, 0xFF8ECBEA);
        if (game == null) {
            graphics.text(this.font, Component.literal("Ready for your next game?"), left, top + 26, 0xFFFFFFFF);
            graphics.text(this.font, Component.literal("Add .psp packages to your PlayStation5/Games folder."), left, top + 48, 0xFFB8CDDD);
            return;
        }

        graphics.text(this.font, Component.literal(truncate(game.title(), Math.max(18, w * 54 / 100))), left, top + 25, 0xFFFFFFFF);
        String line1 = game.description().isBlank()
                ? "Your installed game is ready in the PlayMe5 library."
                : game.description();
        graphics.text(this.font, Component.literal(truncate(line1, Math.max(26, w * 55 / 100))), left, top + 48, 0xFFDAEAF5);
        graphics.text(this.font,
                Component.literal(game.hasCompiledGame()
                        ? "CUSTOM COMPILED GAME  •  .G PAYLOAD FOUND"
                        : "PACKAGE INCOMPLETE  •  COMPILED .G FILE NOT FOUND"),
                left, top + 66, game.hasCompiledGame() ? 0xFF85D8FF : 0xFFFFC18C);
        graphics.text(this.font,
                Component.literal(game.version().isBlank() ? game.fileName() : "VERSION  " + game.version()),
                left, top + 84, 0xFF9EB8CB);

        int panelX = w * 62 / 100;
        int panelY = top + 4;
        int panelW = Math.max(80, w * 34 / 100);
        int panelH = Math.max(62, bottom - panelY - 3);
        graphics.fillGradient(panelX - 5, panelY - 5, panelX + panelW + 5, panelY + panelH + 5,
                0x5544B9EF, 0x11102235);
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x99203953);
        drawCover(graphics, game, panelX, panelY, panelW, panelH);
        graphics.fillGradient(panelX, panelY + panelH - 26, panelX + panelW, panelY + panelH,
                0x00030D1A, 0xBB030D1A);
        graphics.text(this.font, Component.literal(game.title()), panelX + 8, panelY + panelH - 18, 0xFFEAF7FF);
    }

    private void drawCover(GuiGraphicsExtractor graphics, GameLibrary.GameEntry game,
                           int x, int y, int width, int height) {
        graphics.fillGradient(x, y, x + width, y + height, 0xFF125177, 0xFF071B32);
        CoverTexture cover = covers.get(game.key());
        if (cover != null) {
            float scale = Math.min(width / (float) cover.width(), height / (float) cover.height());
            int drawW = Math.max(1, Math.round(cover.width() * scale));
            int drawH = Math.max(1, Math.round(cover.height() * scale));
            int drawX = x + (width - drawW) / 2;
            int drawY = y + (height - drawH) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, cover.identifier(),
                    drawX, drawY, 0.0F, 0.0F, drawW, drawH, cover.width(), cover.height());
        } else {
            String initials = initials(game.title());
            graphics.centeredText(this.font, Component.literal(initials),
                    x + width / 2, y + height / 2 - 4, 0xFFE9F8FF);
        }
    }

    private void drawBottomCards(GuiGraphicsExtractor graphics, int w, int h) {
        int y = h - 64;
        int gap = 8;
        int left = 22;
        int cardW = Math.max(64, (w - left * 2 - gap * 2) / 3);
        drawBottomCard(graphics, left, y, cardW, "Video", "MEDIA");
        drawBottomCard(graphics, left + cardW + gap, y, cardW, "Recently Played", "COLLECTION");
        drawBottomCard(graphics, left + (cardW + gap) * 2, y, cardW, "Game Library", "GAMES");
    }

    private void drawBottomCard(GuiGraphicsExtractor graphics, int x, int y, int width,
                                String title, String subtitle) {
        graphics.fillGradient(x, y, x + width, y + 39, 0xCC183B59, 0xDD071629);
        graphics.outline(x, y, width, 39, 0x5578B8D5);
        graphics.text(this.font, Component.literal(subtitle), x + 8, y + 6, 0xFF7DBADF);
        graphics.text(this.font, Component.literal(title), x + 8, y + 21, 0xFFF0F8FF);
    }

    private void drawFooter(GuiGraphicsExtractor graphics, int w, int h) {
        graphics.fill(0, h - 19, w, h, 0xAA030B15);
        graphics.text(this.font, Component.literal(status), 22, h - 13, 0xFFC8DCEB);
        graphics.text(this.font, Component.literal(seatedMode ? "CTRL+G  LEAVE SOFA" : "CTRL+E  POWER OFF"),
                Math.max(22, w - 145), h - 13, 0xFF8ABDD9);
    }

    private String truncate(String value, int maxWidth) {
        if (this.font.width(value) <= maxWidth) {
            return value;
        }
        String trimmed = value;
        while (!trimmed.isEmpty() && this.font.width(trimmed + "...") > maxWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + "...";
    }

    private static String initials(String title) {
        String[] words = title.trim().split("\\s+");
        if (words.length == 0 || words[0].isBlank()) {
            return "GAME";
        }
        if (words.length == 1) {
            return words[0].substring(0, Math.min(3, words[0].length())).toUpperCase();
        }
        return (words[0].charAt(0) + "" + words[1].charAt(0)).toUpperCase();
    }

    private record CoverTexture(Identifier identifier, int width, int height) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
