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
import java.util.zip.*;

final class Z3PackFiles {
    private static final long MAX_IMPORT = 8L * 1024 * 1024 * 1024;
    static File copyImport(Context context, Uri uri) throws Exception {
        String name = "";
        try (android.database.Cursor c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        }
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
    static void exportPack(Context context, Uri uri, Version version, String[] parts) throws Exception {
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
            for (String part : parts) {
                if (!java.util.Arrays.asList("mods","config","shaderpacks","resourcepacks","saves","options.txt").contains(part)) continue;
                add(zip, root, new File(root, part), part);
            }
        }
    }
    private static void add(ZipOutputStream zip, File root, File file, String path) throws IOException {
        if (!file.exists() || !file.getCanonicalPath().startsWith(root.getPath() + File.separator)) return;
        if (java.nio.file.Files.isSymbolicLink(file.toPath())) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) add(zip, root, child, path + "/" + child.getName());
        } else if (file.isFile()) {
            zip.putNextEntry(new ZipEntry("overrides/" + path));
            try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
                byte[] buffer = new byte[65536]; int n;
                while ((n = in.read(buffer)) != -1) zip.write(buffer, 0, n);
            }
            zip.closeEntry();
        }
    }
}
