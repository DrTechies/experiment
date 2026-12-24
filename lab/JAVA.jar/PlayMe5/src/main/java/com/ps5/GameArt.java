package com.ps5;

import com.twelvemonkeys.imageio.plugins.bmp.ICOImageReaderSpi;
import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads icon.* and thumbnail.* from PSP packages. Custom formats store zlib-compressed RGBA pixels. */
public record GameArt(BufferedImage icon, BufferedImage thumbnail, List<String> problems) {
    private static final String[] ICONS = {"psgi", "psng", "png", "ico", "jpg"};
    private static final String[] THUMBS = {"thu", "psng", "png", "jpg", "jpeg", "webp"};

    public static GameArt read(Path psp) {
        List<String> problems = new ArrayList<>();
        Map<String, byte[]> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(psp))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (!name.startsWith("icon.") && !name.startsWith("thumbnail.")) continue;
                byte[] data = zip.readNBytes(8_000_001);
                if (data.length > 8_000_000) problems.add(name + " is too big");
                else files.put(name, data);
            }
        } catch (IOException e) {
            problems.add(e.getMessage());
        }
        return new GameArt(pick(files, "icon", ICONS, true, problems),
                pick(files, "thumbnail", THUMBS, false, problems), problems);
    }

    private static BufferedImage pick(Map<String, byte[]> files, String base,
                                      String[] types, boolean icon, List<String> problems) {
        for (String type : types) {
            byte[] data = files.get(base + "." + type);
            if (data == null) continue;
            try { return decode(data, type, icon); }
            catch (Exception e) { problems.add(base + "." + type + ": " + e.getMessage()); }
        }
        return null;
    }

    private static BufferedImage decode(byte[] data, String type, boolean icon) throws Exception {
        if (type.equals("psgi") || type.equals("thu") || type.equals("psng")) {
            return custom(data, type, icon ? 128 : 1028);
        }
        int exact = !icon ? 0 : type.equals("png") ? 64 : 32;
        ImageReader reader = switch (type) {
            case "webp" -> new WebPImageReaderSpi().createReaderInstance();
            case "ico" -> new ICOImageReaderSpi().createReaderInstance();
            default -> ImageIO.getImageReadersByFormatName(type.equals("png") ? "png" : "jpeg").next();
        };
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(in);
            int count = type.equals("ico") ? reader.getNumImages(true) : 1;
            for (int i = 0; i < count; i++) {
                int w = reader.getWidth(i), h = reader.getHeight(i);
                if (exact > 0 && (w != exact || h != exact)) continue;
                if (w > 1028 || h > 1028) throw new IOException("larger than 1028px");
                return reader.read(i);
            }
            throw new IOException("invalid image dimensions");
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage custom(byte[] data, String type, int max) throws Exception {
        String magic = type.equals("psgi") ? "PSGI" : type.equals("thu") ? "PTHU" : "PSNG";
        if (data.length < 13 || !new String(data, 0, 4).equals(magic) || data[4] != 1) {
            throw new IOException("not a " + magic + " file");
        }
        ByteBuffer head = ByteBuffer.wrap(data, 5, 8);
        int w = head.getInt(), h = head.getInt();
        if (w < 1 || h < 1 || w > max || h > max) throw new IOException("invalid image size");
        byte[] rgba = new InflaterInputStream(new ByteArrayInputStream(data, 13, data.length - 13))
                .readNBytes(w * h * 4);
        if (rgba.length != w * h * 4) throw new IOException("file is cut short");
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < w * h; i++) {
            int o = i * 4;
            image.setRGB(i % w, i / w, (rgba[o + 3] & 255) << 24
                    | (rgba[o] & 255) << 16 | (rgba[o + 1] & 255) << 8 | rgba[o + 2] & 255);
        }
        return image;
    }
}
