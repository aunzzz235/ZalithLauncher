package net.kdt.pojavlaunch;

import android.content.Context;
import android.net.Uri;
import android.provider.OpenableColumns;
import com.movtery.zalithlauncher.feature.version.Version;
import com.movtery.zalithlauncher.feature.version.VersionInfo;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.*;
import java.util.Locale;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.zip.ZipFile;
import java.nio.file.*;
import com.movtery.zalithlauncher.feature.mod.modpack.install.LocalPackArchive;
import java.util.zip.*;

final class Z3PackFiles {
    private static final long MAX_IMPORT = 8L * 1024 * 1024 * 1024;
    static File copyImport(Context context, Uri uri) throws Exception {
        String name = displayName(context, uri);
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        String ext = lower.endsWith(".mrpack") ? ".mrpack" : lower.endsWith(".zip") ? ".zip" : null;
        if (ext == null) throw new IOException("Select a .zip or .mrpack file");
        File target = File.createTempFile("z3-import-", ext, context.getCacheDir());
        try (InputStream in = context.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(target)) {
            if (in == null) throw new IOException("Cannot open file");
            byte[] buffer = new byte[65536]; int n; long count = 0;
            while ((n = in.read(buffer)) != -1) {
                count += n;
                if (count > MAX_IMPORT) throw new IOException("Archive exceeds 8 GiB");
                out.write(buffer, 0, n);
            }
        } catch (Exception e) { target.delete(); throw e; }
        return target;
    }
    static int exportPack(Context context, Uri uri, Version version, String[] parts, boolean mrpack, String[] selectedMods) throws Exception {
        if (!mrpack) {
            OutputStream stream = context.getContentResolver().openOutputStream(uri, "w");
            if (stream == null) throw new IOException("Cannot open output");
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(stream))) {
                return LocalPackArchive.writeSelected(zip, version.getGameDir(), Arrays.asList(parts), selectedMods == null ? null : Arrays.asList(selectedMods), "");
            }
        }
        VersionInfo info = version.getVersionInfo();
        if (info == null) throw new IOException("Version metadata unavailable");
        JSONObject deps = new JSONObject().put("minecraft", info.getMinecraftVersion());
        boolean supported = false;
        if (info.getLoaderInfo() != null) for (VersionInfo.LoaderInfo loader : info.getLoaderInfo()) {
            String key;
            switch (loader.getName().toLowerCase(Locale.ROOT)) {
                case "fabric": key = "fabric-loader"; break;
                case "quilt": key = "quilt-loader"; break;
                case "forge": key = "forge"; break;
                case "neoforge": key = "neoforge"; break;
                default: continue;
            }
            deps.put(key, loader.getVersion()); supported = true;
        }
        if (!supported) throw new IOException("Export currently requires Fabric, Quilt, Forge or NeoForge");
        JSONObject manifest = new JSONObject().put("formatVersion", 1).put("game","minecraft")
            .put("versionId","1").put("name",version.getVersionName()).put("files",new JSONArray()).put("dependencies",deps);
        File root = version.getGameDir().getCanonicalFile();
        OutputStream stream = context.getContentResolver().openOutputStream(uri, "w");
        if (stream == null) throw new IOException("Cannot open output");
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(stream))) {
            zip.putNextEntry(new ZipEntry("modrinth.index.json"));
            zip.write(manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); zip.closeEntry();
            return LocalPackArchive.writeSelected(zip, root, Arrays.asList(parts), selectedMods == null ? null : Arrays.asList(selectedMods), "overrides/");
        }
    }
    static String displayName(Context context, Uri uri) throws IOException {
        try (android.database.Cursor c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        }
        throw new IOException("File name unavailable");
    }

    static int[] copyResources(Context context, List<Uri> uris, File gameDir, String part) throws Exception {
        if (!Arrays.asList("mods", "resourcepacks", "shaderpacks").contains(part)) throw new IOException("Unsupported import type");
        Path root = gameDir.getCanonicalFile().toPath();
        Files.createDirectories(root);
        Path folder = root.resolve(part);
        if (Files.isSymbolicLink(folder)) throw new IOException("Unsafe destination");
        Files.createDirectories(folder);
        int imported = 0, skipped = 0;
        java.util.List<Path> installed = new java.util.ArrayList<>();
        try {
        for (Uri uri : uris) {
            String name = displayName(context, uri);
            if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains(":") || name.equals(".") || name.equals(".."))
                throw new IOException("Unsafe file name");
            String lower = name.toLowerCase(Locale.ROOT);
            if (part.equals("mods") ? !lower.endsWith(".jar") : !lower.endsWith(".zip"))
                throw new IOException("Wrong file type: " + name);
            Path target = folder.resolve(name);
            if (Files.isSymbolicLink(target)) throw new IOException("Unsafe destination");
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) { skipped++; continue; }
            Path temp = Files.createTempFile(folder, ".z3-import-", ".tmp");
            try {
                try (InputStream in = context.getContentResolver().openInputStream(uri); OutputStream out = Files.newOutputStream(temp)) {
                    if (in == null) throw new IOException("Cannot open " + name);
                    byte[] buffer = new byte[65536]; long size = 0; int n;
                    while ((n = in.read(buffer)) != -1) {
                        if ((size += n) > MAX_IMPORT) throw new IOException("File exceeds 8 GiB");
                        out.write(buffer, 0, n);
                    }
                }
                try (ZipFile verify = new ZipFile(temp.toFile())) { if (verify.size() == 0) throw new IOException("Empty archive: " + name); }
                Files.move(temp, target);
                installed.add(target);
                imported++;
            } finally { Files.deleteIfExists(temp); }
        }
        } catch (Exception ex) {
            for (Path path : installed) try { Files.deleteIfExists(path); } catch (IOException cleanup) { ex.addSuppressed(cleanup); }
            throw ex;
        }
        return new int[]{imported, skipped};
    }
}
