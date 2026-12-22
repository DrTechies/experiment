package dev.gptid;

import com.google.gson.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ModrinthManager {
    private static final String API = "https://api.modrinth.com/v2";
    private static final String UA = "GPT-Dimension/1.0.0 (https://github.com/DrTechies/experiment)";
    private static final long MAX_DOWNLOAD = 256L * 1024L * 1024L;
    private static final long MAX_UNPACKED = 2L * 1024L * 1024L * 1024L;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private ModrinthManager() {}

    public static String search(String query, String kind) throws Exception {
        if (query == null || query.isBlank()) throw new IllegalArgumentException("Search query cannot be empty.");
        String type = switch (normalizeKind(kind)) {
            case "mod" -> "mod";
            case "shader" -> "shader";
            case "world" -> "modpack";
            default -> throw new IllegalArgumentException("Unknown search type.");
        };
        String facets = "[[\"project_type:" + type + "\"],[\"versions:26.3\"]"
            + (type.equals("mod") ? ",[\"categories:fabric\"]" : "") + "]";
        JsonObject result = getJson(API + "/search?query=" + enc(query) + "&facets=" + enc(facets)
            + "&limit=10&index=relevance").getAsJsonObject();
        StringBuilder output = new StringBuilder("Modrinth results for Minecraft 26.3 (").append(kind).append("):");
        int count = 0;
        for (JsonElement item : result.getAsJsonArray("hits")) {
            JsonObject hit = item.getAsJsonObject();
            String projectId = str(hit,"project_id");
            JsonArray versions = getVersions(projectId, normalizeKind(kind));
            if (versions.isEmpty()) continue;
            JsonObject version = versions.get(0).getAsJsonObject();
            output.append("\n- ").append(str(hit,"title")).append(" | project_id=").append(projectId)
                .append(" | version_id=").append(str(version,"id"))
                .append(" | release=").append(str(version,"version_number"))
                .append(" | downloads=").append(num(hit,"downloads"))
                .append(" | ").append(shorten(str(hit,"description"),220));
            if (normalizeKind(kind).equals("world")) output.append(" | install only if archive contains level.dat");
            output.append("\n  Install only after explicit approval: {\"tool\":\"modrinth_install\",\"project_id\":\"")
                .append(projectId).append("\",\"kind\":\"").append(normalizeKind(kind))
                .append("\",\"version_id\":\"").append(str(version,"id")).append("\"}");
            if (++count == 5) break;
        }
        if (count == 0) output.append("\nNo exact Minecraft 26.3 release was found.");
        return output.toString();
    }

    public static String install(String projectId, String kind, String versionId, Path gameDir) throws Exception {
        if (gameDir == null) throw new IOException("Minecraft game directory is unavailable.");
        String type = normalizeKind(kind);
        JsonObject version;
        if (versionId != null && !versionId.isBlank()) {
            version = getJson(API + "/version/" + encPath(versionId)).getAsJsonObject();
        } else {
            JsonArray versions = getVersions(projectId,type);
            if (versions.isEmpty()) throw new IOException("No compatible Minecraft 26.3 release exists.");
            version = versions.get(0).getAsJsonObject();
        }
        if (!isCompatibleVersion(version,type)) throw new IOException("Selected release is not compatible with Minecraft 26.3"
            + (type.equals("mod") ? " and Fabric" : "") + ".");
        if (version.has("project_id") && !projectId.equals(str(version,"project_id"))) {
            throw new IOException("Selected version belongs to a different project.");
        }
        Set<String> visited = new HashSet<>();
        Path installed = installVersion(version,type,gameDir,visited,0);
        boolean restart = type.equals("mod");
        String message = "Installed " + installed.getFileName() + " into " + installed.getParent().getFileName() + ".";
        if (type.equals("shader") && !containsJar(gameDir.resolve("mods"),"iris")) {
            JsonArray iris = getVersions("YL57xq9U","mod");
            if (iris.isEmpty()) {
                message += " No compatible Fabric Iris release is available yet; the shader pack will not load until Iris is installed.";
            } else {
                installVersion(iris.get(0).getAsJsonObject(),"mod",gameDir,visited,0);
                restart = true;
                message += " Installed compatible Fabric Iris and its required dependencies.";
            }
        }
        return restart ? "RESTART_REQUIRED: " + message + " Accept the restart prompt to close Minecraft, then reopen this SKlauncher instance."
            : "INSTALLED: " + message;
    }

    public static String updateWorldIcon(Path worldRoot, String query) throws Exception {
        if (worldRoot == null || !Files.isDirectory(worldRoot)) throw new IOException("Active world folder was not found.");
        String url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch="
            + enc("filetype:bitmap " + query) + "&gsrnamespace=6&gsrlimit=100&prop=imageinfo"
            + "&iiprop=url%7Csize%7Cmime&iiurlwidth=128&format=json";
        JsonObject root = getJson(url).getAsJsonObject();
        JsonObject pages = root.has("query") ? root.getAsJsonObject("query").getAsJsonObject("pages") : null;
        if (pages == null) throw new IOException("No image results were found.");
        JsonObject selected = null;
        long smallest = Long.MAX_VALUE;
        for (Map.Entry<String,JsonElement> entry : pages.entrySet()) {
            JsonObject page = entry.getValue().getAsJsonObject();
            if (!page.has("imageinfo") || page.getAsJsonArray("imageinfo").isEmpty()) continue;
            JsonObject info = page.getAsJsonArray("imageinfo").get(0).getAsJsonObject();
            String mime = str(info,"mime");
            long size = longNum(info,"size");
            if ((!mime.equals("image/png") && !mime.equals("image/jpeg"))
                || intNum(info,"width") < 64 || intNum(info,"height") < 64 || size <= 0) continue;
            if (size < smallest) { smallest = size; selected = info; }
        }
        if (selected == null) throw new IOException("No qualifying PNG/JPEG was found in the first 100 results.");
        String imageUrl = selected.has("thumburl") ? str(selected,"thumburl") : str(selected,"url");
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(getBytes(imageUrl,32L*1024L*1024L)));
        if (source == null) throw new IOException("Selected image could not be decoded.");
        int side = Math.min(source.getWidth(),source.getHeight());
        int sx=(source.getWidth()-side)/2, sy=(source.getHeight()-side)/2;
        BufferedImage icon = new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = icon.createGraphics();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source,0,0,64,64,sx,sy,sx+side,sy+side,null);
        } finally { g.dispose(); }
        Path target=worldRoot.resolve("icon.png");
        if (Files.exists(target)) Files.copy(target,worldRoot.resolve("icon-"+Instant.now().toEpochMilli()+".png.bak"),StandardCopyOption.COPY_ATTRIBUTES);
        Path temp=worldRoot.resolve("icon.png.tmp");
        ImageIO.write(icon,"PNG",temp.toFile());
        moveReplace(temp,target);
        return "Updated active world icon.png from the smallest qualifying original file among the first 100 Wikimedia Commons results; previous icon backed up.";
    }

    public static boolean isCompatibleVersion(JsonObject version,String kind) {
        if (version == null || !contains(version.getAsJsonArray("game_versions"),"26.3")) return false;
        return !"mod".equalsIgnoreCase(kind) || contains(version.getAsJsonArray("loaders"),"fabric");
    }
    public static String safeFileName(String name) {
        if (name == null) return "download";
        String safe=name.replaceAll("[^A-Za-z0-9._-]","_").replaceAll("\\.{2,}","_").replaceAll("^\\.+","");
        if (safe.isBlank() || safe.equals(".") || safe.equals("..")) return "download";
        return safe.length()>120 ? safe.substring(safe.length()-120) : safe;
    }
    public static boolean isSafeArchiveEntry(String name) {
        if (name == null || name.isBlank()) return false;
        String path=name.replace('\\','/');
        if (path.startsWith("/") || path.matches("^[A-Za-z]:.*")) return false;
        for (String part:path.split("/")) if (part.equals("..")) return false;
        return true;
    }
    public static boolean healthCheck() {
        try { return getJson(API+"/tag/loader") != null; } catch(Exception ignored) { return false; }
    }

    private static Path installVersion(JsonObject version,String kind,Path gameDir,Set<String> visited,int depth) throws Exception {
        if (depth>8) throw new IOException("Dependency nesting exceeded the safety limit.");
        String id=str(version,"id");
        if (!id.isBlank() && !visited.add(id)) return null;
        if (kind.equals("mod")) installDependencies(version,gameDir,visited,depth+1);
        JsonArray files=version.getAsJsonArray("files");
        if (files==null || files.isEmpty()) throw new IOException("Release has no downloadable file.");
        JsonObject chosen=files.get(0).getAsJsonObject();
        for(JsonElement item:files) if(item.getAsJsonObject().has("primary") && item.getAsJsonObject().get("primary").getAsBoolean()) { chosen=item.getAsJsonObject(); break; }
        String name=safeFileName(str(chosen,"filename")), lower=name.toLowerCase(Locale.ROOT);
        if(kind.equals("mod") && !lower.endsWith(".jar")) throw new IOException("Mod download is not a JAR.");
        if(kind.equals("shader") && !lower.endsWith(".zip")) throw new IOException("Shader download is not a ZIP.");
        if(kind.equals("world") && !lower.endsWith(".zip") && !lower.endsWith(".mrpack")) throw new IOException("World archive must be ZIP or MRPACK.");
        if(longNum(chosen,"size")>MAX_DOWNLOAD) throw new IOException("Download exceeds 256 MB.");
        byte[] bytes=getBytes(str(chosen,"url"),MAX_DOWNLOAD);
        JsonObject hashes=chosen.has("hashes") ? chosen.getAsJsonObject("hashes") : null;
        String expected=hashes==null ? "" : str(hashes,"sha512");
        String actual=hex(MessageDigest.getInstance("SHA-512").digest(bytes));
        if(expected.isBlank() || !expected.equalsIgnoreCase(actual)) throw new IOException("SHA-512 verification failed; file discarded.");
        if(kind.equals("world")) return extractWorld(bytes,name,gameDir.resolve("saves"),str(version,"name"));
        Path dir=kind.equals("mod") ? gameDir.resolve("mods") : gameDir.resolve("shaderpacks");
        Files.createDirectories(dir);
        Path target=dir.resolve(name);
        if(Files.exists(target)) target=dir.resolve(name.substring(0,name.lastIndexOf('.'))+"-"+id+name.substring(name.lastIndexOf('.')));
        Path temp=target.resolveSibling(target.getFileName()+".tmp");
        Files.write(temp,bytes); moveReplace(temp,target);
        return target;
    }

    private static void installDependencies(JsonObject version,Path gameDir,Set<String> visited,int depth) throws Exception {
        JsonArray deps=version.has("dependencies") ? version.getAsJsonArray("dependencies") : new JsonArray();
        for(JsonElement item:deps) {
            JsonObject dep=item.getAsJsonObject();
            if(!"required".equals(str(dep,"dependency_type"))) continue;
            JsonObject required=null;
            String versionId=str(dep,"version_id"), projectId=str(dep,"project_id");
            if(!versionId.isBlank()) required=getJson(API+"/version/"+encPath(versionId)).getAsJsonObject();
            else if(!projectId.isBlank()) {
                JsonArray versions=getVersions(projectId,"mod");
                if(!versions.isEmpty()) required=versions.get(0).getAsJsonObject();
            }
            if(required==null || !isCompatibleVersion(required,"mod")) throw new IOException("A required dependency has no compatible 26.3 Fabric release.");
            installVersion(required,"mod",gameDir,visited,depth+1);
        }
    }

    private static boolean containsJar(Path dir,String prefix) {
        if(!Files.isDirectory(dir)) return false;
        try(var files=Files.list(dir)) {
            return files.anyMatch(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(prefix)
                && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"));
        } catch(IOException ignored) { return false; }
    }

    private static Path extractWorld(byte[] bytes,String archiveName,Path saves,String displayName) throws Exception {
        Files.createDirectories(saves);
        Path tempRoot=saves.resolve(".gptid-"+UUID.randomUUID()); Files.createDirectories(tempRoot);
        long unpacked=0; int entries=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                if(++entries>100_000) throw new IOException("World archive has too many entries.");
                if(!isSafeArchiveEntry(entry.getName())) throw new IOException("Unsafe archive path: "+entry.getName());
                Path out=tempRoot.resolve(entry.getName()).normalize();
                if(!out.startsWith(tempRoot)) throw new IOException("Archive path escaped extraction root.");
                if(entry.isDirectory()) Files.createDirectories(out);
                else {
                    Files.createDirectories(out.getParent());
                    try(OutputStream stream=Files.newOutputStream(out)) {
                        byte[] buffer=new byte[8192]; int read;
                        while((read=zip.read(buffer))!=-1) {
                            unpacked+=read; if(unpacked>MAX_UNPACKED) throw new IOException("Unpacked world exceeds 2 GB.");
                            stream.write(buffer,0,read);
                        }
                    }
                }
                zip.closeEntry();
            }
        } catch(Exception error) { deleteTree(tempRoot); throw error; }
        List<Path> levels;
        try(var walk=Files.walk(tempRoot)) {
            levels=walk.filter(p->p.getFileName().toString().equals("level.dat"))
                .sorted(Comparator.comparingInt(Path::getNameCount)).toList();
        }
        if(levels.isEmpty()) { deleteTree(tempRoot); throw new IOException("Archive contains no Minecraft level.dat save."); }
        Path worldFolder=levels.get(0).getParent();
        String stem=displayName==null || displayName.isBlank()
            ? archiveName.replaceFirst("(?i)\\.(zip|mrpack)$","") : displayName;
        Path destination=saves.resolve(safeFileName(stem));
        if(Files.exists(destination)) destination=saves.resolve(safeFileName(stem)+"-"+Instant.now().toEpochMilli());
        moveReplace(worldFolder,destination); deleteTree(tempRoot); return destination;
    }

    private static JsonArray getVersions(String project,String kind) throws Exception {
        if(project==null || project.isBlank()) return new JsonArray();
        String url=API+"/project/"+encPath(project)+"/version?game_versions="+enc("[\"26.3\"]");
        if(kind.equals("mod")) url+="&loaders="+enc("[\"fabric\"]");
        JsonElement result=getJson(url);
        return result.isJsonArray()?result.getAsJsonArray():new JsonArray();
    }
    private static JsonElement getJson(String url) throws Exception {
        URI uri=URI.create(url); String host=uri.getHost()==null?"":uri.getHost().toLowerCase(Locale.ROOT);
        if(!"https".equalsIgnoreCase(uri.getScheme()) || !(host.equals("api.modrinth.com")||host.equals("commons.wikimedia.org")))
            throw new IOException("Unapproved API host: "+host);
        HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(25))
            .header("User-Agent",UA).header("Accept","application/json").GET().build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if(response.statusCode()<200||response.statusCode()>=300) throw new IOException("HTTP "+response.statusCode()+": "+shorten(response.body(),240));
        return JsonParser.parseString(response.body());
    }
    private static byte[] getBytes(String url,long max) throws Exception {
        URI uri=URI.create(url);
        for(int redirects=0;redirects<=4;redirects++) {
            String host=uri.getHost()==null?"":uri.getHost().toLowerCase(Locale.ROOT);
            if(!"https".equalsIgnoreCase(uri.getScheme()) || !(host.equals("cdn.modrinth.com")||host.equals("upload.wikimedia.org")))
                throw new IOException("Refusing download from unapproved host: "+host);
            HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(60)).header("User-Agent",UA).GET().build();
            HttpResponse<InputStream> response=HTTP.send(request,HttpResponse.BodyHandlers.ofInputStream());
            int status=response.statusCode();
            if(status>=300&&status<400) {
                String location=response.headers().firstValue("location").orElseThrow(()->new IOException("Redirect missing Location."));
                uri=uri.resolve(location); response.body().close(); continue;
            }
            if(status<200||status>=300) { response.body().close(); throw new IOException("Download returned HTTP "+status); }
            try(InputStream in=response.body();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[8192]; long total=0; int read;
                while((read=in.read(buffer))!=-1) { total+=read; if(total>max) throw new IOException("Download exceeds size limit."); out.write(buffer,0,read); }
                return out.toByteArray();
            }
        }
        throw new IOException("Too many file redirects.");
    }
    private static String normalizeKind(String kind) {
        return switch(kind==null?"":kind.toLowerCase(Locale.ROOT).trim()) {
            case "mod","mods" -> "mod";
            case "shader","shaderpack","shaders" -> "shader";
            case "world","map","maps" -> "world";
            default -> throw new IllegalArgumentException("kind must be mod, shader, or world");
        };
    }
    private static boolean contains(JsonArray a,String value) { if(a==null)return false; for(JsonElement e:a) if(e.getAsString().equals(value))return true; return false; }
    private static String str(JsonObject o,String k) { return o!=null&&o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsString():""; }
    private static long num(JsonObject o,String k) { try{return o.get(k).getAsLong();}catch(Exception e){return 0;} }
    private static long longNum(JsonObject o,String k) { try{return o.get(k).getAsLong();}catch(Exception e){return 0;} }
    private static int intNum(JsonObject o,String k) { try{return o.get(k).getAsInt();}catch(Exception e){return 0;} }
    private static String enc(String s) { return URLEncoder.encode(s==null?"":s,StandardCharsets.UTF_8); }
    private static String encPath(String s) { return enc(s).replace("+","%20"); }
    private static String shorten(String s,int max) { return s==null?"":s.length()<=max?s:s.substring(0,max)+"..."; }
    private static String hex(byte[] bytes) { StringBuilder b=new StringBuilder(); for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v)); return b.toString(); }
    private static void moveReplace(Path a,Path b) throws IOException {
        try{Files.move(a,b,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(a,b,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static void deleteTree(Path root) throws IOException {
        if(!Files.exists(root))return; try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
    }
}
