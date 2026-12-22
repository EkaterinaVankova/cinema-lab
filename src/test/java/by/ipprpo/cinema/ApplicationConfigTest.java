package by.ipprpo.cinema;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationConfigTest {
    @TempDir
    Path directory;

    @Test
    void explicitPathOverridesEnvironmentPath() {
        ApplicationConfig config = ApplicationConfig.load("config/dev.properties", "config/test.properties");

        assertEquals("dev", config.environment());
        assertEquals(3, config.hallCapacity());
        assertEquals(Duration.ofMinutes(2), config.holdDuration());
    }

    @Test
    void loadsUsingEnvironmentPath() {
        ApplicationConfig config = ApplicationConfig.load(null, "config/test.properties");

        assertEquals("test", config.environment());
        assertEquals(6, config.hallCapacity());
        assertEquals(Duration.ofMinutes(5), config.holdDuration());
    }

    @ParameterizedTest
    @CsvSource({
        "cinema.hall.capacity, 0, must be greater than zero",
        "cinema.hall.capacity, -1, must be greater than zero",
        "cinema.hall.capacity, six, must be an integer",
        "cinema.booking.hold.minutes, 0, must be greater than zero",
        "cinema.booking.hold.minutes, -5, must be greater than zero",
        "cinema.booking.hold.minutes, abc, must be an integer",
        "app.environment, prod, must be dev or test"
    })
    void rejectsInvalidSettings(String key, String value, String message) throws IOException {
        String valid = Files.readString(Path.of("config", "dev.properties"));
        Path path = Files.writeString(directory.resolve("bad.properties"), valid + "\n" + key + "=" + value + "\n");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(path.toString(), null));
        assertEquals(key + " " + message + ".", error.getMessage());
    }

    @Test
    void rejectsMissingSetting() throws IOException {
        Path path = Files.writeString(directory.resolve("missing-setting.properties"),
                "app.environment=dev\ncinema.hall.capacity=3\n");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(path.toString(), null));
        assertEquals("Missing required setting: cinema.booking.hold.minutes", error.getMessage());
    }

    @Test
    void rejectsMissingPath() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(null, null));
        assertTrue(error.getMessage().contains("-Dapp.config"));
    }

    @Test
    void rejectsMissingFile() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(directory.resolve("missing.properties").toString(), null));
        assertTrue(error.getMessage().contains("Cannot read configuration file"));
    }
}
