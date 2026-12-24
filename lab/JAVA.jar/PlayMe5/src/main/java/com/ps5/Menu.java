package com.ps5;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/** PS5-inspired dashboard. The image is rendered at 16:9 and scaled onto the in-game TV. */
public final class Menu {
    public static final int W = 960, H = 540;
    public enum Kind { NONE, PLAY, LEAVE, POWER_OFF, RESTART }
    public record Action(Kind kind, Path game) {}
    private static final Action NONE = new Action(Kind.NONE, null);
    private static final String[] TABS = {"Games", "Store", "Settings", "Quit", "Safe Mode"};
    private static final Color[] ACCENTS = {
            new Color(0x4C8DFF), new Color(0x35C9A5), new Color(0xF2A93B), new Color(0xE8628A)
    };
    private static final String[] ACCENT_NAMES = {"Blue", "Mint", "Amber", "Rose"};

    private final Path root, gamesDir, storeDir, config;
    private final Store online;
    private final Properties settings = new Properties();
    private final Map<Path, GameArt> art = new HashMap<>();
    private List<Path> library = List.of(), shop = List.of();
    private int tab, row;
    private boolean inContent, confirm;
    public boolean safe;
    public String message = "";

    public Menu(Path root) {
        this.root = root;
        gamesDir = root.resolve("Games");
        storeDir = root.resolve("Store");
        config = root.resolve("settings.properties");
        online = new Store(storeDir);
        if (Files.exists(config)) {
            try (InputStream in = Files.newInputStream(config)) { settings.load(in); }
            catch (IOException e) { message = "Settings could not be read"; }
        }
        scan();
    }

    public void scan() {
        try {
            library = list(gamesDir);
            shop = list(storeDir);
            art.keySet().removeIf(path -> !library.contains(path));
        } catch (IOException e) {
            message = e.getMessage();
        }
        row = Math.max(0, Math.min(row, Math.max(0, rows() - 1)));
    }

    private static List<Path> list(Path dir) throws IOException {
        Files.createDirectories(dir);
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".psp"))
                    .sorted().toList();
        }
    }

    private static String label(Path p) {
        return p.getFileName().toString().replaceAll("(?i)\\.psp$", "");
    }

    private boolean on(String key) { return settings.getProperty(key, "on").equals("on"); }

    private int accent() {
        try { return Math.floorMod(Integer.parseInt(settings.getProperty("accent", "0")), ACCENTS.length); }
        catch (NumberFormatException e) { return 0; }
    }

    private List<String> options() {
        return switch (tab) {
            case 2 -> List.of(
                    "Accent colour|" + ACCENT_NAMES[accent()],
                    "24-hour clock|" + (on("clock24") ? "on" : "off"),
                    "Background motion|" + (on("motion") ? "on" : "off"),
                    "Start-up animation|" + (on("boot") ? "on" : "off"));
            case 3 -> List.of("Leave the sofa|", "Turn off console|");
            case 4 -> List.of("Safe mode (no pictures or motion)|" + (safe ? "on" : "off"),
                    "Restart console|", "Reset settings|");
            default -> List.of();
        };
    }

    private int rows() {
        return switch (tab) {
            case 0 -> library.size();
            case 1 -> shop.size();
            default -> options().size();
        };
    }

    public boolean bootAnimation() { return on("boot") && !safe; }

    public Action key(String key) {
        message = "";
        boolean wasConfirm = confirm;
        confirm = false;

        if (!inContent) {
            if (key.equals("left")) { tab = Math.floorMod(tab - 1, TABS.length); row = 0; }
            if (key.equals("right")) { tab = (tab + 1) % TABS.length; row = 0; }
            if (tab == 1) online.refresh();
            if ((key.equals("down") || key.equals("enter")) && rows() > 0) inContent = true;
            if (key.equals("back") && tab != 0) { tab = 0; row = 0; }
            return NONE;
        }

        boolean sideways = tab == 0;
        if (key.equals("back") || (key.equals("up") && (sideways || row == 0))) {
            inContent = false;
            return NONE;
        }
        if (key.equals(sideways ? "left" : "up")) row = Math.max(0, row - 1);
        if (key.equals(sideways ? "right" : "down")) row = Math.min(rows() - 1, row + 1);
        if (!key.equals("enter") || rows() == 0) return NONE;

        try {
            switch (tab) {
                case 0 -> {
                    Path game = library.get(row);
                    return new Action(Kind.PLAY, game);
                }
                case 1 -> {
                    Path from = shop.get(row), to = gamesDir.resolve(from.getFileName()).normalize();
                    if (!to.getParent().equals(gamesDir.normalize())) {
                        message = "Invalid package path";
                    } else if (Files.exists(to)) {
                        message = label(from) + " is already installed";
                    } else {
                        BigDecimal price = Store.price(from);
                        if (price == null) message = "This game's price cannot be read";
                        else if (price.signum() > 0) message = "This prototype store only installs free packages";
                        else {
                            Files.copy(from, to);
                            message = "Installed " + label(from);
                            scan();
                        }
                    }
                }
                case 2 -> {
                    if (row == 0) settings.setProperty("accent", String.valueOf((accent() + 1) % ACCENTS.length));
                    else {
                        String keyName = row == 1 ? "clock24" : row == 2 ? "motion" : "boot";
                        settings.setProperty(keyName, on(keyName) ? "off" : "on");
                    }
                    storeSettings();
                }
                case 3 -> { return new Action(row == 0 ? Kind.LEAVE : Kind.POWER_OFF, null); }
                default -> {
                    if (row == 0) safe = !safe;
                    if (row == 1) { tab = 0; row = 0; inContent = false; return new Action(Kind.RESTART, null); }
                    if (row == 2) { settings.clear(); storeSettings(); message = "Settings reset"; }
                }
            }
        } catch (IOException e) {
            message = "Failed: " + e.getMessage();
        }
        return NONE;
    }

    private void storeSettings() throws IOException {
        Files.createDirectories(root);
        try (OutputStream out = Files.newOutputStream(config)) { settings.store(out, "PlayMe5 settings"); }
    }

    private GameArt art(Path game) { return art.computeIfAbsent(game, GameArt::read); }

    public BufferedImage render(float time, String player) {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        Color accent = ACCENTS[accent()];
        g.setPaint(new GradientPaint(0, 0, new Color(0x072745), W, H, new Color(0x030812)));
        g.fillRect(0, 0, W, H);

        Path selected = tab == 0 && row < library.size() ? library.get(row) : null;
        BufferedImage hero = selected == null || safe ? null : art(selected).thumbnail();
        if (hero != null) {
            double scale = Math.max(W / (double) hero.getWidth(), H / (double) hero.getHeight());
            int iw = (int) (hero.getWidth() * scale), ih = (int) (hero.getHeight() * scale);
            g.drawImage(hero, (W - iw) / 2, (H - ih) / 2, iw, ih, null);
            g.setPaint(new LinearGradientPaint(0, 0, 0, H,
                    new float[] {0, .33f, .67f, 1f},
                    new Color[] {new Color(0, 0, 0, 180), new Color(0, 0, 0, 35),
                            new Color(0, 0, 0, 95), new Color(0, 0, 0, 225)}));
            g.fillRect(0, 0, W, H);
        } else {
            float t = on("motion") && !safe ? time : 0;
            glow(g, 710 + (float) Math.sin(t / 60) * 55, 140, 420, accent, 68);
            glow(g, 170, 510 + (float) Math.cos(t / 75) * 40, 390, new Color(0x356CB4), 40);
        }

        drawTop(g, player, accent);
        if (tab == 0) drawLibrary(g, accent);
        else if (tab == 1) drawStore(g, accent);
        else drawOptions(g, accent);
        g.setFont(font(Font.PLAIN, 15));
        g.setColor(new Color(255, 255, 255, 170));
        g.drawString(message.isEmpty()
                ? "ARROWS  MOVE       ENTER  SELECT       ESC  BACK       CTRL+G  STAND UP       CTRL+E  POWER OFF"
                : message, 34, H - 18);
        g.dispose();
        return image;
    }

    private void drawTop(Graphics2D g, String player, Color accent) {
        int x = 38;
        for (int i = 0; i < TABS.length; i++) {
            String label = TABS[i];
            g.setFont(font(i == tab ? Font.BOLD : Font.PLAIN, 20));
            int width = g.getFontMetrics().stringWidth(label);
            if (i == tab && !inContent) {
                g.setColor(new Color(255, 255, 255, 32));
                g.fill(new RoundRectangle2D.Float(x - 12, 17, width + 24, 40, 30, 30));
            }
            g.setColor(i == tab ? Color.WHITE : new Color(255, 255, 255, 150));
            g.drawString(label, x, 44);
            if (i == tab) {
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Float(x, 55, width, 3, 3, 3));
            }
            x += width + 35;
        }
        g.setFont(font(Font.PLAIN, 16));
        g.setColor(new Color(255, 255, 255, 225));
        String clock = LocalTime.now().format(DateTimeFormatter.ofPattern(on("clock24") ? "HH:mm" : "h:mm a"));
        String right = player + "     " + clock;
        g.drawString(right, W - 35 - g.getFontMetrics().stringWidth(right), 42);
    }

    private void drawLibrary(Graphics2D g, Color accent) {
        if (library.isEmpty()) {
            empty(g, "Games: none", "Add .psp packages to .minecraft/PlayStation5/Games");
            return;
        }
        Path game = library.get(Math.min(row, library.size() - 1));
        g.setFont(font(Font.BOLD, 37));
        g.setColor(Color.WHITE);
        g.drawString(label(game), 42, 178);
        g.setFont(font(Font.PLAIN, 18));
        g.setColor(new Color(255, 255, 255, 210));
        g.drawString("Ready for your next adventure?", 44, 210);

        int x = 36;
        for (int i = 0; i < library.size(); i++) {
            Path p = library.get(i);
            int size = i == row ? 166 : 138;
            int y = 405 - size;
            if (x + size > W - 20) break;
            drawGameCard(g, p, x, y, size, i == row && inContent, accent);
            x += size + 16;
        }

        g.setColor(new Color(255, 255, 255, 25));
        g.fill(new RoundRectangle2D.Float(40, 430, 162, 44, 44, 44));
        g.setColor(inContent ? Color.WHITE : new Color(255, 255, 255, 190));
        g.setFont(font(Font.BOLD, 18));
        g.drawString("▶  Play", 82, 458);
        g.setFont(font(Font.PLAIN, 15));
        g.setColor(new Color(255, 255, 255, 150));
        g.drawString("GAME LIBRARY  /  " + library.size() + " INSTALLED", 42, 498);
    }

    private void drawGameCard(Graphics2D g, Path path, int x, int y, int size, boolean active, Color accent) {
        Shape bounds = new RoundRectangle2D.Float(x, y, size, size, 24, 24);
        GameArt cover = safe ? null : art(path);
        BufferedImage icon = cover == null ? null : cover.icon();
        Shape oldClip = g.getClip();
        g.clip(bounds);
        Color base = ACCENTS[Math.floorMod(label(path).hashCode(), ACCENTS.length)];
        g.setPaint(new GradientPaint(x, y, base, x + size, y + size, base.darker().darker()));
        g.fillRect(x, y, size, size);
        if (icon != null) g.drawImage(icon, x, y, size, size, null);
        else {
            g.setFont(font(Font.BOLD, 18));
            g.setColor(Color.WHITE);
            String title = label(path);
            g.drawString(title.length() > 12 ? title.substring(0, 11) + "…" : title, x + 12, y + size - 18);
        }
        g.setClip(oldClip);
        g.setStroke(new BasicStroke(active ? 4 : 1));
        g.setColor(active ? Color.WHITE : new Color(255, 255, 255, 65));
        g.draw(active ? new RoundRectangle2D.Float(x - 5, y - 5, size + 10, size + 10, 30, 30) : bounds);
    }

    private void drawStore(Graphics2D g, Color accent) {
        g.setFont(font(Font.BOLD, 34));
        g.setColor(Color.WHITE);
        g.drawString("Store", 42, 130);
        if (shop.isEmpty()) empty(g, "Nothing in the store yet", online.status.isEmpty() ? "No packages found" : online.status);
        int first = Math.max(0, row - 4);
        for (int i = first; i < Math.min(shop.size(), first + 5); i++) {
            Path p = shop.get(i);
            item(g, i - first, i == row, label(p), Store.price(p) == null ? "Unavailable" :
                    Store.price(p).signum() == 0 ? "Free" : "Paid package", accent);
        }
    }

    private void drawOptions(Graphics2D g, Color accent) {
        g.setFont(font(Font.BOLD, 34));
        g.setColor(Color.WHITE);
        g.drawString(TABS[tab], 42, 130);
        List<String> items = options();
        int first = Math.max(0, row - 4);
        for (int i = first; i < Math.min(items.size(), first + 6); i++) {
            String[] split = items.get(i).split("\\|", -1);
            item(g, i - first, i == row, split[0], split.length > 1 ? split[1] : "", accent);
        }
    }

    private void item(Graphics2D g, int index, boolean picked, String name, String value, Color accent) {
        int y = 160 + index * 62;
        boolean active = picked && inContent;
        g.setColor(new Color(255, 255, 255, active ? 45 : 16));
        g.fill(new RoundRectangle2D.Float(42, y, W - 84, 51, 16, 16));
        if (active) {
            g.setColor(accent);
            g.fill(new RoundRectangle2D.Float(42, y + 9, 5, 32, 5, 5));
        }
        g.setFont(font(Font.PLAIN, 20));
        g.setColor(Color.WHITE);
        g.drawString(name, 68, y + 33);
        g.setColor(accent);
        g.drawString(value, W - 58 - g.getFontMetrics().stringWidth(value), y + 33);
    }

    private static void empty(Graphics2D g, String title, String hint) {
        g.setFont(font(Font.BOLD, 28));
        g.setColor(Color.WHITE);
        g.drawString(title, (W - g.getFontMetrics().stringWidth(title)) / 2, 280);
        g.setFont(font(Font.PLAIN, 17));
        g.setColor(new Color(255, 255, 255, 160));
        g.drawString(hint, (W - g.getFontMetrics().stringWidth(hint)) / 2, 312);
    }

    private static Font font(int style, int size) { return new Font(Font.SANS_SERIF, style, size); }

    private static void glow(Graphics2D g, float x, float y, float radius, Color color, int alpha) {
        g.setPaint(new RadialGradientPaint(x, y, radius, new float[] {0, 1},
                new Color[] {new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha),
                        new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fillRect(0, 0, W, H);
    }
}
