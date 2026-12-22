package by.ipprpo.cinema;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

public record ApplicationConfig(String environment, int hallCapacity, Duration holdDuration) {

    public static ApplicationConfig load(String propertyPath, String environmentPath) {
        String path = propertyPath != null ? propertyPath : environmentPath;
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Set -Dapp.config or APP_CONFIG to a configuration file.");
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of(path))) {
            properties.load(reader);
        } catch (InvalidPathException ex) {
            throw new IllegalArgumentException("Invalid configuration file path.");
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid .properties file format.");
        } catch (IOException ex) {
            throw new IllegalArgumentException("Cannot read configuration file. Check the path and permissions.");
        }

        String environment = required(properties, "app.environment");
        if (!environment.equals("dev") && !environment.equals("test")) {
            throw new IllegalArgumentException("app.environment must be dev or test.");
        }
        int capacity = positiveInteger(properties, "cinema.hall.capacity");
        int holdMinutes = positiveInteger(properties, "cinema.booking.hold.minutes");
        return new ApplicationConfig(environment, capacity, Duration.ofMinutes(holdMinutes));
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required setting: " + key);
        }
        return value.trim();
    }

    private static int positiveInteger(Properties properties, String key) {
        int value;
        try {
            value = Integer.parseInt(required(properties, key));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(key + " must be an integer.");
        }
        if (value <= 0) {
            throw new IllegalArgumentException(key + " must be greater than zero.");
        }
        return value;
    }
}
