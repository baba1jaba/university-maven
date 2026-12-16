package university.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Loads and validates external application properties. */
public record ApplicationConfig(String environment, int maxGroupStudents, int maxStudentCourses) {

    public ApplicationConfig {
        if (!"dev".equals(environment) && !"test".equals(environment)) {
            throw new IllegalArgumentException("app.environment must be dev or test");
        }
        if (maxGroupStudents <= 0) {
            throw new IllegalArgumentException("max.group.students must be greater than zero");
        }
        if (maxStudentCourses <= 0) {
            throw new IllegalArgumentException("max.student.courses must be greater than zero");
        }
    }

    public static ApplicationConfig load(Path file) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Cannot read configuration file: " + file, exception);
        }
        return new ApplicationConfig(
                required(properties, "app.environment"),
                integer(properties, "max.group.students"),
                integer(properties, "max.student.courses")
        );
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required setting: " + key);
        }
        return value.trim();
    }

    private static int integer(Properties properties, String key) {
        try {
            return Integer.parseInt(required(properties, key));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(key + " must be an integer");
        }
    }
}
