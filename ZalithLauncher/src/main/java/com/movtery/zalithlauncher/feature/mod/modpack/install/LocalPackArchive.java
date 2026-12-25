package com.movtery.zalithlauncher.feature.mod.modpack.install;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Self-contained ZIP packs, separate from manifest/network modpack installers. */
public final class LocalPackArchive {
    public static final List<String> PARTS = Collections.unmodifiableList(Arrays.asList(
        "mods", "resourcepacks", "shaderpacks", "config", "defaultconfigs",
        "saves", "datapacks", "kubejs", "scripts", "server-resource-packs", "options.txt", "servers.dat"));
    private static final long LIMIT = 4L * 1024 * 1024 * 1024;
    private static final int MAX_ENTRIES = 20000;
    private LocalPackArchive() {}

    public static final class Result {
        public final int imported, skipped;
        Result(int imported, int skipped) { this.imported = imported; this.skipped = skipped; }
    }
    private static final class Item {
        final ZipEntry entry;
        final String relative, part, prefix;
        Item(ZipEntry entry, String relative, String part, String prefix) {
            this.entry = entry; this.relative = relative; this.part = part; this.prefix = prefix;
        }
    }
    private static String join(String[] pieces, int start, int end) {
        return String.join("/", Arrays.copyOfRange(pieces, start, end));
    }
    private static String[] safePieces(String name) throws IOException {
        if (name.startsWith("/") || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0 || name.indexOf('\0') >= 0)
            throw new IOException("Unsafe ZIP path: " + name);
        String trimmed = name.endsWith("/") ? name.substring(0, name.length()-1) : name;
        String[] pieces = trimmed.split("/", -1);
        for (String p : pieces) if (p.isEmpty() || p.equals(".") || p.equals(".."))
            throw new IOException("Unsafe ZIP path: " + name);
        return pieces;
    }
    private static Item classify(ZipEntry entry, String[] pieces) {
        if (entry.isDirectory() || pieces[0].equals("__MACOSX")) return null;
        // A ZIP can contain a common folder, .minecraft, or both.
        for (int i = 0; i < pieces.length && i <= 4; i++) {
            String part = pieces[i].toLowerCase(Locale.ROOT);
            if (!PARTS.contains(part)) continue;
            boolean singleFile = part.endsWith(".txt") || part.endsWith(".dat");
            if (singleFile != (i == pieces.length-1)) continue;
            String rest = i == pieces.length-1 ? "" : "/" + join(pieces,i+1,pieces.length);
            return new Item(entry, part + rest, part, join(pieces,0,i));
        }
        // A ZIP containing just JARs can be imported as mods; never guess whether nested ZIPs are shaders/resources.
        String name = pieces[pieces.length-1], lower = name.toLowerCase(Locale.ROOT);
        if (pieces.length <= 3 && (lower.endsWith(".jar") || lower.endsWith(".jar.disabled")))
            return new Item(entry, "mods/" + name, "mods", join(pieces,0,pieces.length-1));
        return null;
    }
    private static List<Item> plan(ZipFile zip) throws IOException {
        List<Item> items = new ArrayList<>();
        Set<String> names = new HashSet<>(), destinations = new HashSet<>();
        String prefix = null;
        long total = 0; int count = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (++count > MAX_ENTRIES) throw new IOException("Too many ZIP entries");
            if (!names.add(entry.getName())) throw new IOException("Duplicate ZIP path");
            String[] pieces = safePieces(entry.getName());
            Item item = classify(entry, pieces);
            if (item == null) continue;
            // Root-level JARs can coexist with explicit root-level resource folders.
            if (prefix != null && !prefix.equals(item.prefix)) throw new IOException("Multiple pack roots: extract one pack at a time");
            prefix = item.prefix;
            if (!destinations.add(item.relative.toLowerCase(Locale.ROOT))) throw new IOException("Duplicate destination: " + item.relative);
            if (entry.getSize() > LIMIT || (entry.getSize() >= 0 && (total += entry.getSize()) > LIMIT))
                throw new IOException("Selected pack exceeds 4 GiB");
            items.add(item);
        }
        if (items.isEmpty()) throw new IOException("No mods, resourcepacks, shaderpacks or other supported game folders in ZIP");
        return items;
    }
    public static Map<String,Integer> inspect(File archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive)) {
            Map<String,Integer> counts = new LinkedHashMap<>();
            for (Item item : plan(zip)) counts.put(item.part, counts.getOrDefault(item.part, 0) + 1);
            return counts;
        }
    }
    private static Path safeDestination(Path root, String relative) throws IOException {
        Path dest = root.resolve(relative).normalize();
        if (!dest.startsWith(root) || Files.isSymbolicLink(dest)) throw new IOException("Unsafe destination: " + relative);
        for (Path parent = dest.getParent(); parent != null && !parent.equals(root); parent = parent.getParent()) {
            if (Files.isSymbolicLink(parent) || (Files.exists(parent, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)))
                throw new IOException("Unsafe destination: " + relative);
        }
        return dest;
    }
    public static Result importInto(File archive, File directory, Collection<String> parts) throws IOException {
        Path root = directory.getCanonicalFile().toPath();
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, ".z3-import-");
        List<Path> staged = new ArrayList<>(), installed = new ArrayList<>();
        int skipped = 0; long total = 0;
        try (ZipFile zip = new ZipFile(archive)) {
            List<Item> items = plan(zip);
            byte[] buffer = new byte[65536];
            for (Item item : items) {
                if (!parts.contains(item.part)) continue;
                Path dest = safeDestination(root, item.relative);
                if (Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) { skipped++; continue; }
                Path output = stage.resolve(item.relative).normalize();
                if (!output.startsWith(stage)) throw new IOException("Unsafe staging path");
                Files.createDirectories(output.getParent());
                try (InputStream in = zip.getInputStream(item.entry);
                     OutputStream out = Files.newOutputStream(output, StandardOpenOption.CREATE_NEW)) {
                    java.util.zip.CRC32 crc = new java.util.zip.CRC32(); long written = 0;
                    int n; while ((n = in.read(buffer)) != -1) {
                        total += n; written += n;
                        if (total > LIMIT) throw new IOException("Extraction exceeds 4 GiB");
                        crc.update(buffer, 0, n); out.write(buffer, 0, n);
                    }
                    if (item.entry.getSize() >= 0 && written != item.entry.getSize() ||
                        item.entry.getCrc() >= 0 && crc.getValue() != item.entry.getCrc())
                        throw new IOException("Corrupt ZIP entry: " + item.entry.getName());
                }
                staged.add(output);
            }
            for (Path source : staged) {
                Path dest = safeDestination(root, stage.relativize(source).toString());
                if (Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) { skipped++; continue; }
                Files.createDirectories(dest.getParent());
                Files.move(source, dest);
                installed.add(dest);
            }
            return new Result(installed.size(), skipped);
        } catch (IOException | RuntimeException error) {
            for (Path file : installed) try { Files.deleteIfExists(file); } catch (IOException ignored) {}
            throw error;
        } finally { deleteTree(stage); }
    }
    private static void deleteTree(Path root) {
        try (java.util.stream.Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) {} });
        } catch (IOException ignored) {}
    }

    /** Use a plain prefix for ZIP or overrides/ for a Modrinth manifest pack. */
    public static int writeSelected(ZipOutputStream zip, File directory, Collection<String> parts,
                                    Collection<String> selectedMods, String prefix) throws IOException {
        Path root = directory.getCanonicalFile().toPath();
        int[] files = {0}; long[] bytes = {0};
        for (String part : PARTS) {
            if (!parts.contains(part)) continue;
            Path source = safeDestination(root, part);
            if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) continue;
            if ("mods".equals(part) && selectedMods != null) {
                for (String name : selectedMods) {
                    if (name.contains("/") || name.contains("\\") || !name.toLowerCase(Locale.ROOT).matches(".*\\.jar(\\.disabled)?$")) throw new IOException("Invalid mod filename");
                    Path mod = safeDestination(root, "mods/" + name);
                    if (Files.isRegularFile(mod, LinkOption.NOFOLLOW_LINKS)) add(zip, root, mod, prefix, files, bytes);
                }
            } else add(zip, root, source, prefix, files, bytes);
        }
        return files[0];
    }
    private static void add(ZipOutputStream zip, Path root, Path file, String prefix, int[] files, long[] bytes) throws IOException {
        if (Files.isSymbolicLink(file)) return;
        if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
            try (DirectoryStream<Path> children = Files.newDirectoryStream(file)) {
                for (Path child : children) add(zip, root, child, prefix, files, bytes);
            }
        } else if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            if (++files[0] > MAX_ENTRIES) throw new IOException("Too many export files");
            String relative = root.relativize(file).toString().replace(File.separatorChar, '/');
            safePieces(relative);
            zip.putNextEntry(new ZipEntry(prefix + relative));
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[65536]; int n;
                while ((n = in.read(buffer)) != -1) {
                    bytes[0] += n;
                    if (bytes[0] > LIMIT) throw new IOException("Export exceeds 4 GiB");
                    zip.write(buffer, 0, n);
                }
            }
            zip.closeEntry();
        }
    }
}
