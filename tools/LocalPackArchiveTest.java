import com.movtery.zalithlauncher.feature.mod.modpack.install.LocalPackArchive;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class LocalPackArchiveTest {
    private static void zip(File file, String... paths) throws IOException {
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
            for (String path : paths) {
                out.putNextEntry(new ZipEntry(path)); out.write(path.getBytes("UTF-8")); out.closeEntry();
            }
        }
    }
    private static void check(boolean x, String label) { if (!x) throw new AssertionError(label); }
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("z3pack-test");
        File pack = tmp.resolve("pack.zip").toFile(); Path game = tmp.resolve("game");
        zip(pack, "MyPack/.minecraft/mods/a.jar", "MyPack/.minecraft/resourcepacks/r.zip",
            "MyPack/.minecraft/shaderpacks/s.zip", "MyPack/.minecraft/config/a.json",
            "MyPack/.minecraft/options.txt", "MyPack/README.md");
        Map<String,Integer> info = LocalPackArchive.inspect(pack);
        check(info.size()==5 && info.containsKey("mods") && info.containsKey("resourcepacks"), "wrapped pack");
        LocalPackArchive.Result r = LocalPackArchive.importInto(pack, game.toFile(), info.keySet());
        check(r.imported==5 && r.skipped==0 && Files.isRegularFile(game.resolve("mods/a.jar")), "import");
        Files.write(game.resolve("mods/a.jar"), new byte[]{42});
        r = LocalPackArchive.importInto(pack, game.toFile(), info.keySet());
        check(r.imported==0 && r.skipped==5 && Files.readAllBytes(game.resolve("mods/a.jar"))[0]==42, "no overwrite");
        File exported = tmp.resolve("export.zip").toFile();
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(exported))) {
            check(LocalPackArchive.writeSelected(out, game.toFile(), Arrays.asList("mods","resourcepacks"), null, "")==2, "export");
        }
        check(LocalPackArchive.inspect(exported).size()==2, "roundtrip");
        zip(pack,"a.jar","b.jar"); check(LocalPackArchive.inspect(pack).get("mods")==2,"bare jars");
        zip(pack,"../mods/evil.jar"); try { LocalPackArchive.inspect(pack); throw new AssertionError("traversal accepted"); } catch (IOException expected) {}
        zip(pack,"First/mods/a.jar","Second/mods/b.jar"); try { LocalPackArchive.inspect(pack); throw new AssertionError("mixed roots accepted"); } catch (IOException expected) {}
        System.out.println("PASS ZIP import/export, nested game directory, selected content, duplicate protection, traversal and roots");
    }
}
