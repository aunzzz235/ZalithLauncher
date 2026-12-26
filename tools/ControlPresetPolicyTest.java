import com.movtery.zalithlauncher.utils.ControlPresetPolicy;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ControlPresetPolicyTest {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("z3-controls-test");
        Path controls = base.resolve("controlmap");
        require(ControlPresetPolicy.shouldInstallDefault(controls.toFile()), "fresh install");
        Files.createDirectory(controls);
        require(ControlPresetPolicy.shouldInstallDefault(controls.toFile()), "empty controls");
        Path stock = controls.resolve("default.json");
        Files.writeString(stock, "{}");
        require(!ControlPresetPolicy.shouldInstallDefault(controls.toFile()), "second startup must not seed duplicate");
        Files.delete(stock);
        Path custom = controls.resolve("My controls.JSON");
        Files.writeString(custom, "{}");
        require(!ControlPresetPolicy.shouldInstallDefault(controls.toFile()), "existing custom layout must be preserved");
        Files.delete(custom);
        require(ControlPresetPolicy.shouldInstallDefault(controls.toFile()), "empty directory after deletion");
        Files.delete(controls);
        Files.delete(base);
        System.out.println("PASS fresh and repeated startup, existing custom control");
    }
}
