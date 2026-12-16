package com.movtery.zalithlauncher.feature.mod.modpack.install;

import android.content.ContentResolver;
import android.net.Uri;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

 /** Imports self-contained ZIP packs into an existing isolated game directory.
  * No overwrite, no executable installation, no guessed Minecraft version. */
public final class RawPackImporter {
    private static final Set<String> ROOTS = new HashSet<>(Arrays.asList(
        "mods", "config", "defaultconfigs", "resourcepacks", "shaderpacks", "saves",
        "scripts", "kubejs", "datapacks", "server-resource-packs"));
    private static final long LIMIT = 4L * 1024 * 1024 * 1024;
    private static final int MAX_ENTRIES = 20000;
    private RawPackImporter() {}
    public static int importInto(ContentResolver resolver, Uri uri, File directory) throws IOException {
        Path root = directory.getCanonicalFile().toPath();
        Files.createDirectories(root);
        Path stage = Files.createTempDirectory(root, ".z3-import-");
        List<Path> staged = new ArrayList<>();
        List<Path> installed = new ArrayList<>();
        try {
            String prefix = null;
            long total = 0L;
            int entries = 0;
            try (InputStream input = resolver.openInputStream(uri)) {
                if (input == null) throw new IOException("Cannot open ZIP");
                try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(input))) {
                    byte[] buffer = new byte[65536];
                    ZipEntry entry;
                    while ((entry = zip.getNextEntry()) != null) {
                        if (++entries > MAX_ENTRIES) throw new IOException("Too many ZIP entries");
                        String name = entry.getName();
                        if (name.startsWith("/") || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0 || name.indexOf('\0') >= 0)
                            throw new IOException("Unsafe ZIP path");
                        String[] pieces = name.split("/");
                        for (String p : pieces) if (p.isEmpty() || p.equals(".") || p.equals(".."))
                            throw new IOException("Unsafe ZIP path");
                        int offset = pieces.length >= 2 && ROOTS.contains(pieces[0]) ? 0 :
                                pieces.length >= 3 && ROOTS.contains(pieces[1]) ? 1 : -1;
                        Path output = null;
                        if (!entry.isDirectory() && offset >= 0) {
                            String currentPrefix = offset == 0 ? "" : pieces[0];
                            if (prefix != null && !prefix.equals(currentPrefix)) throw new IOException("Multiple pack roots");
                            prefix = currentPrefix;
                            Path rel = Paths.get(pieces[offset], Arrays.copyOfRange(pieces, offset+1, pieces.length));
                            output = stage.resolve(rel).normalize();
                            if (!output.startsWith(stage) || Files.exists(output)) throw new IOException("Duplicate/unsafe ZIP entry");
                            Files.createDirectories(output.getParent());
                        }
                        try (OutputStream out = output == null ? null : Files.newOutputStream(output, StandardOpenOption.CREATE_NEW)) {
                            int n;
                            while ((n = zip.read(buffer)) != -1) {
                                total += n;
                                if (total > LIMIT) throw new IOException("ZIP exceeds 4 GiB extraction limit");
                                if (out != null) out.write(buffer, 0, n);
                            }
                        }
                        if (output != null) staged.add(output);
                        zip.closeEntry();
                    }
                }
            }
            if (staged.isEmpty()) throw new IOException("No supported modpack folders found");
            for (Path source : staged) {
                Path dest = root.resolve(stage.relativize(source)).normalize();
                if (!dest.startsWith(root) || Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Existing file: " + root.relativize(dest));
                for (Path parent = dest.getParent(); parent != null && !parent.equals(root); parent = parent.getParent()) {
                    if (Files.isSymbolicLink(parent) || (Files.exists(parent, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)))
                        throw new IOException("Unsafe destination");
                }
            }
            for (Path source : staged) {
                Path dest = root.resolve(stage.relativize(source));
                Files.createDirectories(dest.getParent());
                Files.move(source, dest);
                installed.add(dest);
            }
            return installed.size();
        } catch (IOException | RuntimeException error) {
            for (Path file : installed) try { Files.deleteIfExists(file); } catch (IOException ignored) {}
            throw error;
        } finally {
            org.apache.commons.io.FileUtils.deleteQuietly(stage.toFile());
        }
    }
}