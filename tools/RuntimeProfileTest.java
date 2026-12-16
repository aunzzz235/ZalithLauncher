import com.google.gson.Gson;
import com.movtery.zalithlauncher.launch.RuntimeProfile;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/** Host assertions on the production profile classes with reduced Mojang metadata. */
public final class RuntimeProfileTest {
    static class Fixture {
        int java;
        List<String> libraries;
        List<String> jvm;
    }

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    public static void main(String[] ignored) throws Exception {
        for (String version : Arrays.asList("26.3", "26.4")) {
            Fixture f = new Gson().fromJson(Files.readString(Paths.get("tools/fixtures/" + version + ".json")), Fixture.class);
            RuntimeProfile profile = new RuntimeProfile(f.libraries, f.java);
            check(profile.javaMajor == 25 && profile.sdl && !profile.legacy, version + " runtime");
            check(profile.lwjgl.equals("3.4.1"), version + " LWJGL generation");
            check(profile.jna.equals(version.equals("26.3") ? "5.17.0" : "5.19.1"), version + " JNA");
            check(profile.jarOrder("lwjgl.jar") == 0 && profile.jarOrder("lwjgl-3.4.1-merged-modules.jar") == 1
                    && profile.jarOrder("lwjgl-lwjglx.jar") == -1, "classpath order");
            List<String> args = RuntimeProfile.jvmArguments(f.jvm, "/private/lwjgl:/app/lib", "/cache");
            check(!args.contains("-cp") && !args.contains("${classpath}"), "duplicate classpath");
            check(args.contains("--enable-native-access=ALL-UNNAMED"), "native access");
            check(args.contains("java.base/jdk.internal.misc=ALL-UNNAMED"), "exports");
            check(args.contains("-Djava.library.path=/private/lwjgl:/app/lib"), "Android libraries");
            check(args.stream().noneMatch(s -> s.contains("${natives_directory}")), "unexpanded native directory");
            check(args.contains("-Djna.tmpdir=/cache/jna") && args.contains("-Dio.netty.native.workdir=/cache/netty")
                    && args.contains("-Dorg.lwjgl.system.SharedLibraryExtractPath=/cache/lwjgl"), "writable caches");
            check(new RuntimeProfile(f.libraries, 8).javaMajor == 25, "missing Java metadata");
            System.out.println("PASS Minecraft " + version + " Java " + profile.javaMajor + ", LWJGL "
                    + profile.lwjgl + ", SDL3, JNA " + profile.jna + ", JVM arguments");
        }
        RuntimeProfile old = new RuntimeProfile(List.of("org.lwjgl.lwjgl:lwjgl:2.9.4-nightly-20150209"), 8);
        check(old.legacy && !old.sdl && old.jarOrder("lwjgl-lwjglx.jar") == 3 && old.javaMajor == 8, "LWJGL2");
        RuntimeProfile glfw = new RuntimeProfile(List.of("org.lwjgl:lwjgl:3.3.3"), 21);
        check(!glfw.sdl && glfw.lwjgl.equals("3.3.3") && !glfw.legacy, "GLFW");
        check(new RuntimeProfile(List.of("org.lwjgl:lwjgl:3.4.1"), 25).lwjgl.equals("3.4.1"), "3.4.1");
        check(new RuntimeProfile(List.of("net.java.dev.jna:jna:../../bad"), 17).jna == null, "JNA path");
        check(RuntimeProfile.isMali("Mali-G715") && RuntimeProfile.isMali("ARM Immortalis-G720")
                && !RuntimeProfile.isMali("Adreno 740") && !RuntimeProfile.isMali(null), "Mali selection");
        System.out.println("PASS GLFW compatibility, ABI selection, Mali detection");
    }
}
