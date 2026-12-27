package dev.glacierlabs.glaciertabletop.runtime;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectureBoundaryTest {
    private static final Path JAVA_ROOT = Paths.get("src/main/java/dev/glacierlabs/glaciertabletop");
    private static final Pattern FEATURE_IMPORT = Pattern.compile(
            "import dev\\.glacierlabs\\.glaciertabletop\\.runtime\\.modules\\.([a-z0-9]+)\\."
    );

    @Test
    void publicApiDoesNotDependOnImplementation() throws IOException {
        for (Path source : javaFiles(JAVA_ROOT.resolve("api"))) {
            String content = read(source);
            assertFalse(content.contains("dev.glacierlabs.glaciertabletop.runtime"),
                    () -> source + " imports GlacierTabletop implementation code");
        }
    }

    @Test
    void featuresDoNotImportOtherFeatureImplementations() throws IOException {
        Path features = JAVA_ROOT.resolve("runtime/modules");
        for (Path source : javaFiles(features)) {
            String owner = features.relativize(source).getName(0).toString();
            Matcher matcher = FEATURE_IMPORT.matcher(read(source));
            while (matcher.find()) {
                assertTrue(owner.equals(matcher.group(1)),
                        () -> source + " imports feature implementation " + matcher.group(1));
            }
        }
    }

    private static List<Path> javaFiles(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .collect(Collectors.toList());
        }
    }

    private static String read(Path source) throws IOException {
        return new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
    }
}
