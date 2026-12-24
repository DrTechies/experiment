package com.ps5;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Optional game-store sync. It downloads only .psp packages from the configured public listing. */
public final class Store {
    private static final String REPO = "gmailserviceorg-star/PlayStation5-games2.store.ps5.mc-Minecraft.telupgrade";
    static final String LIST = "https://api.github.com/repos/" + REPO + "/contents/.store/.PlayStation?ref=main";
    static final String RAW = "https://raw.githubusercontent.com/" + REPO + "/main/.store/.PlayStation/";
    private static final int MAX = 24_000_000;
    private static long lastCheck;

    private final String list, raw;
    private final Path cache;
    public volatile String status = "";
    private volatile boolean busy;

    public Store(Path cache) { this(cache, LIST, RAW); }

    Store(Path cache, String list, String raw) {
        this.cache = cache;
        this.list = list;
        this.raw = raw;
    }

    public void refresh() {
        if (busy || System.currentTimeMillis() - lastCheck < 60_000) return;
        busy = true;
        lastCheck = System.currentTimeMillis();
        Thread thread = new Thread(() -> {
            try { sync(); }
            catch (Exception e) { status = "Store unavailable: " + e.getMessage(); }
            finally { busy = false; }
        }, "ps5-store");
        thread.setDaemon(true);
        thread.start();
    }

    public void sync() throws IOException {
        String json = new String(get(list), StandardCharsets.UTF_8);
        Files.createDirectories(cache);
        int found = 0;
        Matcher matcher = Pattern.compile("\"name\"\\s*:\\s*\"([^\"\\\\/]+\\.psp)\"[^{}]*?\"size\"\\s*:\\s*(\\d+)").matcher(json);
        while (matcher.find() && found < 50) {
            String name = matcher.group(1);
            long size = Long.parseLong(matcher.group(2));
            Path file = cache.resolve(name).normalize();
            if (size > MAX || !file.getParent().equals(cache.normalize())) continue;
            found++;
            if (Files.exists(file) && Files.size(file) == size) continue;
            Path part = cache.resolve(name + ".part");
            Files.write(part, get(raw + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20")));
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        }
        status = found == 0 ? "The online store has no games yet" : "";
    }

    private static byte[] get(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(address).toURL().openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent", "PlayMe5-Minecraft-Mod");
        if (connection.getResponseCode() != 200) throw new IOException("HTTP " + connection.getResponseCode());
        try (InputStream in = connection.getInputStream()) {
            byte[] data = in.readNBytes(MAX + 1);
            if (data.length > MAX) throw new IOException("file is too large");
            return data;
        } finally {
            connection.disconnect();
        }
    }

    public static BigDecimal price(Path psp) {
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(psp))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (entry.getName().equals(".cost/play.price")) {
                    return parse(new String(zip.readNBytes(200), StandardCharsets.UTF_8));
                }
            }
            return BigDecimal.ZERO;
        } catch (IOException e) {
            return null;
        }
    }

    static BigDecimal parse(String text) {
        Matcher matcher = Pattern.compile("(?i)^(?:(free)\\s*(?::\\s*(?:free|0))?|(?:(?:payed|paid)\\s*:\\s*)?\\$?(\\d{1,6}(?:\\.\\d{1,2})?)\\$?)$")
                .matcher(text.replace("\uFEFF", "").trim());
        if (!matcher.matches()) return null;
        return matcher.group(1) != null ? BigDecimal.ZERO : new BigDecimal(matcher.group(2));
    }
}
