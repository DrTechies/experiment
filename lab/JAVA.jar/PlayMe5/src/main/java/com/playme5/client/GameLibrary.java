package com.playme5.client;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class GameLibrary {
    private static final int MAX_SETTINGS_BYTES = 64 * 1024;
    private static final int MAX_THUMBNAIL_BYTES = 8 * 1024 * 1024;

    private GameLibrary() {
    }

    static List<GameEntry> scan() {
        for (Path folder : candidateFolders()) {
            if (!Files.isDirectory(folder)) {
                continue;
            }
            List<GameEntry> games = new ArrayList<>();
            try (var files = Files.list(folder)) {
                files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".psp"))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .forEach(path -> games.add(inspect(path)));
            } catch (IOException ignored) {
                // A missing or unreadable folder should not prevent Minecraft from starting.
            }
            if (!games.isEmpty()) {
                return List.copyOf(games);
            }
        }
        return List.of();
    }

    private static List<Path> candidateFolders() {
        List<Path> paths = new ArrayList<>();
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            Path root = Path.of(appData);
            // Support the literal user-specified path and the usual APPDATA layout.
            paths.add(root.resolve("roaming").resolve(".minecraft").resolve("PlayStation5").resolve("Games"));
            paths.add(root.resolve(".minecraft").resolve("PlayStation5").resolve("Games"));
        }
        paths.add(Path.of(System.getProperty("user.home"), ".minecraft", "PlayStation5", "Games"));
        return paths;
    }

    private static GameEntry inspect(Path packagePath) {
        String fallback = stripExtension(packagePath.getFileName().toString());
        String title = fallback;
        String description = "";
        String version = "";
        byte[] thumbnail = new byte[0];
        boolean hasCompiledGame = false;
        long compiledBytes = 0L;
        long size = 0L;
        long modified = 0L;

        try {
            size = Files.size(packagePath);
            modified = Files.getLastModifiedTime(packagePath).toMillis();
        } catch (IOException ignored) {
            // The package may still be readable even if metadata cannot be read.
        }

        try (ZipFile archive = new ZipFile(packagePath.toFile())) {
            Map<String, ZipEntry> entriesByName = new HashMap<>();
            Enumeration<? extends ZipEntry> entries = archive.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.isDirectory()) {
                    entriesByName.put(entry.getName().replace('\\', '/').toLowerCase(Locale.ROOT), entry);
                }
            }

            ZipEntry settings = entriesByName.get("settings.ini");
            Map<String, String> settingsValues = settings == null
                    ? Map.of()
                    : readSettings(archive, settings);

            title = firstNonBlank(settingsValues.get("game_name"), settingsValues.get("name"), title);
            description = firstNonBlank(settingsValues.get("description"), settingsValues.get("summary"), "");
            version = firstNonBlank(settingsValues.get("version"), "");

            // A .g is a custom-compiled binary payload. Do not open it as a ZIP,
            // enumerate source files, or try to interpret its contents here.
            for (Map.Entry<String, ZipEntry> item : entriesByName.entrySet()) {
                if (item.getKey().endsWith(".g")) {
                    long entrySize = item.getValue().getSize();
                    if (entrySize > 0) {
                        hasCompiledGame = true;
                        compiledBytes = entrySize;
                        break;
                    }
                }
            }

            thumbnail = readThumbnail(archive, entriesByName, settingsValues, title);
        } catch (IOException | RuntimeException exception) {
            description = "This .psp file could not be read as a package.";
        }

        String key = packagePath.toAbsolutePath().normalize() + ":" + size + ":" + modified;
        return new GameEntry(key, packagePath.getFileName().toString(), title, description,
                version, thumbnail, hasCompiledGame, compiledBytes);
    }

    private static Map<String, String> readSettings(ZipFile archive, ZipEntry settings) throws IOException {
        Map<String, String> values = new HashMap<>();
        try (InputStream input = archive.getInputStream(settings);
             InputStreamReader decoder = new InputStreamReader(input, StandardCharsets.UTF_8);
             BufferedReader reader = new BufferedReader(decoder)) {
            int consumed = 0;
            String line;
            while ((line = reader.readLine()) != null && consumed < MAX_SETTINGS_BYTES) {
                consumed += line.length() + 1;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) {
                    continue;
                }
                int equals = trimmed.indexOf('=');
                if (equals <= 0) {
                    continue;
                }
                String name = trimmed.substring(0, equals).trim().toLowerCase(Locale.ROOT);
                String value = trimmed.substring(equals + 1).trim();
                values.put(name, value);
            }
        }
        return values;
    }

    private static byte[] readThumbnail(ZipFile archive, Map<String, ZipEntry> entries,
                                        Map<String, String> settings, String title) {
        String configured = firstNonBlank(settings.get("thumbnail"), settings.get("cover"),
                settings.get("icon"), "");
        List<String> candidates = new ArrayList<>();
        if (!configured.isBlank()) {
            candidates.add(configured.replace('\\', '/').toLowerCase(Locale.ROOT));
        }

        String normalizedTitle = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
        for (String name : List.of("thumbnail.png", "cover.png", "game.png", "icon.png",
                "banner.png", "thumbnail.jpg", "cover.jpg", "game.jpg", "icon.jpg")) {
            candidates.add(name);
        }
        if (!normalizedTitle.isBlank()) {
            candidates.add(normalizedTitle + ".png");
            candidates.add(normalizedTitle + ".jpg");
        }

        for (String candidate : candidates) {
            ZipEntry entry = entries.get(candidate);
            if (entry == null) {
                entry = entries.entrySet().stream()
                        .filter(item -> item.getKey().endsWith("/" + candidate))
                        .map(Map.Entry::getValue)
                        .findFirst().orElse(null);
            }
            byte[] data = readImageEntry(archive, entry);
            if (data.length > 0) {
                return data;
            }
        }

        // Last resort: use a packaged PNG/JPEG whose filename suggests artwork.
        for (Map.Entry<String, ZipEntry> item : entries.entrySet()) {
            String name = item.getKey();
            if ((name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg"))
                    && (name.contains("thumb") || name.contains("cover")
                    || name.contains("icon") || name.contains("banner"))) {
                byte[] data = readImageEntry(archive, item.getValue());
                if (data.length > 0) {
                    return data;
                }
            }
        }
        return new byte[0];
    }

    private static byte[] readImageEntry(ZipFile archive, ZipEntry entry) {
        if (entry == null || entry.getSize() <= 0 || entry.getSize() > MAX_THUMBNAIL_BYTES) {
            return new byte[0];
        }
        try (InputStream input = archive.getInputStream(entry);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_THUMBNAIL_BYTES) {
                    return new byte[0];
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (IOException ignored) {
            return new byte[0];
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    record GameEntry(String key, String fileName, String title, String description, String version,
                     byte[] thumbnail, boolean hasCompiledGame, long compiledBytes) {
    }
}
