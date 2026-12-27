package dev.glacierlabs.glaciertabletop.api;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiVersionTest {

    @Test
    void pomApiVersionMatchesTheInterfaceConstant() throws Exception {
        String pom = new String(Files.readAllBytes(Paths.get("pom.xml")), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("<glaciertabletop\\.api\\.version>([^<]+)</glaciertabletop\\.api\\.version>")
                .matcher(pom);
        assertTrue(matcher.find(), "pom.xml must declare glaciertabletop.api.version");
        assertEquals(GlacierTabletopApi.API_VERSION, matcher.group(1).trim());
    }
}
