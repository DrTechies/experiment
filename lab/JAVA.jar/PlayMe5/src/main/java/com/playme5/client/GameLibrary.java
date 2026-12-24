package com.playme5.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

final class GameLibrary {
    private GameLibrary() {
    }

    static List<String> scan() {
        List<String> games = new ArrayList<>();
        for (Path folder : candidateFolders()) {
            if (!Files.isDirectory(folder)) {
                continue;
            }
            try (var files = Files.list(folder)) {
                files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".psp"))
                        .sorted()
                        .forEach(path -> games.add(inspect(path)));
            } catch (Exception ignored) {
                // A missing or unreadable folder should not prevent Minecraft from starting.
            }
            if (!games.isEmpty()) {
                break;
            }
        }
        return games;
    }

    private static List<Path> candidateFolders() {
        List<Path> paths = new ArrayList<>();
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            Path root = Path.of(appData);
            // User-specified path first, followed by the usual Windows Minecraft path.
            paths.add(root.resolve("roaming").resolve(".minecraft").resolve("PlayStation5").resolve("Games"));
            paths.add(root.resolve(".minecraft").resolve("PlayStation5").resolve("Games"));
        }
        paths.add(Path.of(System.getProperty("user.home"), ".minecraft", "PlayStation5", "Games"));
        return paths;
    }

    private static String inspect(Path packagePath) {
        String fallback = stripExtension(packagePath.getFileName().toString());
        String title = fallback;
        boolean hasGameArchive = false;
        int shaderCount = 0;

        try (ZipFile archive = new ZipFile(packagePath.toFile())) {
            ZipEntry settings = archive.getEntry("settings.ini");
            if (settings != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        archive.getInputStream(settings), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String trimmed = line.trim();
                        if (trimmed.toLowerCase(Locale.ROOT).startsWith("game_name=")
                                || trimmed.toLowerCase(Locale.ROOT).startsWith("name=")) {
                            title = trimmed.substring(trimmed.indexOf('=') + 1).trim();
                            break;
                        }
                    }
                }
            }

            Enumeration<? extends ZipEntry> entries = archive.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().toLowerCase(Locale.ROOT).endsWith(".g")) {
                    continue;
                }
                hasGameArchive = true;
                try (ZipInputStream nested = new ZipInputStream(archive.getInputStream(entry))) {
                    ZipEntry nestedEntry;
                    while ((nestedEntry = nested.getNextEntry()) != null) {
                        if (nestedEntry.getName().toLowerCase(Locale.ROOT).endsWith(".psl2")) {
                            shaderCount++;
                        }
                    }
                }
            }
            return title + "  |  .g: " + (hasGameArchive ? "found" : "missing")
                    + "  |  PSSL2 shaders: " + shaderCount;
        } catch (Exception exception) {
            return fallback + "  |  invalid .psp archive";
        }
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
