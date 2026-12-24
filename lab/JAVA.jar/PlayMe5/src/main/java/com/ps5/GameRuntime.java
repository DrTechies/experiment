package com.ps5;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Runs a .psp game on the console VM: no Java, filesystem or network access for game bytecode. */
public final class GameRuntime {
    public record Draw(int x, int y, int w, int h, int color, String text) {}
    public String title = "Untitled";
    public final List<Draw> draws = new ArrayList<>();
    public final Set<String> held = new HashSet<>();
    private Vm vm;
    private final Map<String, Vm> shaders = new HashMap<>();
    private final Random random = new Random();
    private int ticks;
    private final Properties saved = new Properties();
    private final Path saveFile;
    private boolean dirty;

    public GameRuntime(Path psp) throws IOException {
        Map<String, byte[]> outer;
        try (InputStream in = Files.newInputStream(psp)) {
            outer = unzip(in);
        }
        for (String line : new String(outer.getOrDefault("settings.ini", new byte[0]), StandardCharsets.UTF_8).split("\\n")) {
            if (line.toLowerCase().startsWith("title=") || line.toLowerCase().startsWith("game_name=")) {
                title = line.substring(line.indexOf('=') + 1).trim();
            }
        }
        byte[] g = outer.entrySet().stream().filter(e -> e.getKey().toLowerCase().endsWith(".g"))
                .map(Map.Entry::getValue).findFirst()
                .orElseThrow(() -> new IOException("No .g file inside"));
        Map<String, byte[]> game = unzip(new ByteArrayInputStream(g));
        saveFile = psp.toAbsolutePath().getParent().resolveSibling("Saves").resolve(psp.getFileName() + ".save");
        if (Files.exists(saveFile)) {
            try (InputStream in = Files.newInputStream(saveFile)) { saved.load(in); }
        }
        if (!game.containsKey("game.pso")) throw new IOException("No compiled game.pso inside the .g file");
        for (var e : game.entrySet()) {
            String n = e.getKey().replace('\\', '/');
            if (n.startsWith("shaders/") && n.endsWith(".pso")) {
                shaders.put(n.substring(8, n.length() - 4), new Vm(e.getValue(), this::system));
            }
        }
        vm = new Vm(game.get("game.pso"), this::system);
        guard(() -> {
            vm.budget = 2_000_000;
            shaders.values().forEach(v -> { v.budget = 100_000; v.run(0); });
            vm.run(0);
        });
    }

    // The complete syscall surface exposed to compiled game code; no direct host access.
    private Object system(int id, Object[] a) {
        switch (id) {
            case 0 -> emit(new Draw(i(a[0]), i(a[1]), i(a[2]), i(a[3]), i(a[4]), null));
            case 1 -> emit(new Draw(i(a[1]), i(a[2]), 0, 0,
                    a.length > 3 ? i(a[3]) : 0xFFFFFF, Vm.text(a[0])));
            case 2 -> shade(Vm.text(a[0]));
            case 3 -> { return held.contains(Vm.text(a[0])) ? 1.0 : 0.0; }
            case 4 -> {
                String key = Vm.text(a[0]), value = Vm.text(a[1]);
                if (key.length() > 100 || (!saved.containsKey(key) && saved.size() >= 100)) {
                    throw new IllegalStateException("save data limit");
                }
                if (!value.equals(saved.setProperty(key, value))) dirty = true;
            }
            case 5 -> { return saved.getProperty(Vm.text(a[0]), ""); }
            case 6 -> { return Math.floor(Vm.num(a[0]) + random.nextDouble() * (Vm.num(a[1]) - Vm.num(a[0]) + 1)); }
            case 7 -> { return Math.sin(Vm.num(a[0])); }
            case 8 -> { return Math.cos(Vm.num(a[0])); }
            case 9 -> { return Math.abs(Vm.num(a[0])); }
            case 10 -> { return Math.min(Vm.num(a[0]), Vm.num(a[1])); }
            case 11 -> { return Math.max(Vm.num(a[0]), Vm.num(a[1])); }
            case 12 -> { return Math.floor(Vm.num(a[0])); }
            case 13 -> { return Vm.text(a[0]); }
            case 14 -> {
                try { return Double.parseDouble(Vm.text(a[0])); }
                catch (NumberFormatException e) { return 0.0; }
            }
            default -> throw new IllegalStateException("unknown game call");
        }
        return 0.0;
    }

    private static int i(Object o) { return (int) Vm.num(o); }

    private void emit(Draw d) {
        if (draws.size() >= 6000) throw new IllegalStateException("too many draw calls");
        draws.add(d);
    }

    private void shade(String name) {
        Vm shader = shaders.get(name);
        if (shader == null) throw new IllegalStateException("no shader " + name);
        int function = shader.find("shade");
        if (function < 0) throw new IllegalStateException("shader has no shade(x,y,t) function");
        shader.budget = 1_000_000;
        for (int y = 0; y < 45; y++) for (int x = 0; x < 80; x++) {
            emit(new Draw(x * 4, y * 4, 4, 4,
                    i(shader.run(function, (double) x, (double) y, ticks / 20.0)), null));
        }
    }

    private void guard(Runnable task) throws IOException {
        try { task.run(); }
        catch (RuntimeException e) { throw new IOException("Game error: " + e.getMessage(), e); }
    }

    public void flush() throws IOException {
        if (!dirty) return;
        Files.createDirectories(saveFile.getParent());
        try (OutputStream out = Files.newOutputStream(saveFile)) { saved.store(out, title); }
        dirty = false;
    }

    public void frame() throws IOException {
        draws.clear();
        ticks++;
        vm.budget = 2_000_000;
        guard(() -> {
            int update = vm.find("update"), draw = vm.find("draw");
            if (update >= 0) vm.run(update);
            if (draw >= 0) vm.run(draw);
        });
    }

    private static Map<String, byte[]> unzip(InputStream source) throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        int total = 0;
        try (ZipInputStream zip = new ZipInputStream(source)) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (entry.isDirectory()) continue;
                byte[] data = zip.readNBytes(24_000_001);
                total += data.length;
                if (data.length > 24_000_000 || total > 24_000_000 || files.size() >= 200) {
                    throw new IOException("Game package is too large");
                }
                files.put(entry.getName(), data);
            }
        }
        return files;
    }
}
