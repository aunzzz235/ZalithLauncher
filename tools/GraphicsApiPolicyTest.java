import com.movtery.zalithlauncher.launch.GraphicsApiPolicy;

public final class GraphicsApiPolicyTest {
    private static void check(String mode, String raw, boolean vk, String expected, boolean write) {
        String actual = GraphicsApiPolicy.resolve(mode, raw, vk);
        if (!expected.equals(actual)) throw new AssertionError(mode + ": " + actual + " != " + expected);
        if (GraphicsApiPolicy.shouldWrite(mode, raw, actual) != write) throw new AssertionError(mode + ": unexpected write");
    }
    public static void main(String[] args) {
        check("follow", "\"vulkan\"", true, "vulkan", false);
        check("follow", "\"opengl\"", true, "opengl", false);
        check("follow", null, true, "opengl", false);
        check("opengl", "\"vulkan\"", true, "opengl", true);
        check("first_opengl", null, true, "opengl", true);
        check("first_opengl", "\"vulkan\"", true, "vulkan", false);
        check("first_opengl", "\"opengl\"", true, "opengl", false);
        check("vulkan", "\"opengl\"", true, "vulkan", true);
        check("vulkan", "\"opengl\"", false, "opengl", false);
        check("follow", "\"vulkan\"", false, "opengl", true);
        check("bad", "\"invalid\"", true, "opengl", true);
        if (!"\"opengl\"".equals(GraphicsApiPolicy.encode("opengl"))) throw new AssertionError("encoding");
        System.out.println("PASS Graphics API policy, first launch, follow mode and unsupported Vulkan");
    }
}
