package university;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import university.config.ApplicationConfig;

class ApplicationConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsBothProjectConfigurations() {
        ApplicationConfig dev = ApplicationConfig.load(Path.of("config/dev.properties"));
        ApplicationConfig test = ApplicationConfig.load(Path.of("config/test.properties"));
        assertEquals("dev", dev.environment());
        assertEquals(1, dev.maxGroupStudents());
        assertEquals(1, dev.maxStudentCourses());
        assertEquals("test", test.environment());
        assertEquals(2, test.maxGroupStudents());
        assertEquals(2, test.maxStudentCourses());
    }

    @Test
    void rejectsNonIntegerValue() throws IOException {
        assertRejected("app.environment=dev\nmax.group.students=abc\nmax.student.courses=1\n",
                "max.group.students must be an integer");
    }

    @Test
    void rejectsMissingSetting() throws IOException {
        assertRejected("app.environment=dev\nmax.student.courses=1\n", "Missing required setting: max.group.students");
    }

    @Test
    void rejectsZeroLimit() throws IOException {
        assertRejected("app.environment=dev\nmax.group.students=0\nmax.student.courses=1\n",
                "max.group.students must be greater than zero");
    }

    @Test
    void rejectsNegativeLimit() throws IOException {
        assertRejected("app.environment=test\nmax.group.students=2\nmax.student.courses=-1\n",
                "max.student.courses must be greater than zero");
    }

    @Test
    void rejectsUnknownEnvironment() throws IOException {
        assertRejected("app.environment=production\nmax.group.students=2\nmax.student.courses=2\n",
                "app.environment must be dev or test");
    }

    @Test
    void rejectsMissingFile() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(tempDir.resolve("missing.properties")));
        assertTrue(error.getMessage().contains("Cannot read configuration file"));
    }

    private void assertRejected(String text, String expected) throws IOException {
        Path file = tempDir.resolve("invalid.properties");
        Files.writeString(file, text);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ApplicationConfig.load(file));
        assertEquals(expected, error.getMessage());
    }
}
