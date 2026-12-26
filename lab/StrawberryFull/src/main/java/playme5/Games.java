package playme5;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** A .psp is a zip with settings.ini and NAME.g; the .g is a zip with main.psl2. */
public final class Games {
    public record Game(String title, String code) {}

    public static List<Game> scan(Path folder) {
        List<Game> games = new ArrayList<>();
        try {
            Files.createDirectories(folder);
            try (var files = Files.newDirectoryStream(folder, "*.psp")) {
                for (Path f : files) {
                    try { games.add(load(f)); }
                    catch (Exception e) { System.err.println("[PlayMe5] skipped " + f.getFileName() + ": " + e.getMessage()); }
                }
            }
        } catch (IOException e) {
            System.err.println("[PlayMe5] " + e);
        }
        games.sort(Comparator.comparing(Game::title));
        return games;
    }

    static Game load(Path file) throws IOException {
        if (Files.size(file) > 1_000_000) throw new IOException("file too big");
        String title = file.getFileName().toString().replaceAll("\\.psp$", "");
        byte[] inner = null;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (e.getName().equals("settings.ini")) {
                    for (String line : new String(read(zip), StandardCharsets.UTF_8).split("\n"))
                        if (line.startsWith("name=")) title = line.substring(5).trim();
                } else if (e.getName().endsWith(".g")) inner = read(zip);
            }
        }
        if (inner == null) throw new IOException("no .g file inside");
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(inner))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; )
                if (e.getName().equals("main.psl2")) return new Game(title, new String(read(zip), StandardCharsets.UTF_8));
        }
        throw new IOException("no main.psl2 inside the .g");
    }

    private static byte[] read(InputStream in) throws IOException {
        byte[] data = in.readNBytes(1_000_001);
        if (data.length > 1_000_000) throw new IOException("entry too big");
        return data;
    }
}
