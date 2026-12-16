package university;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import university.config.ApplicationConfig;
import university.model.Course;
import university.model.Enrollment;
import university.model.Student;
import university.monitoring.MetricsConfiguration;
import university.repository.CourseRepository;
import university.repository.InMemoryCourseRepository;
import university.service.EnrollmentService;

class EnrollmentConfigurationTest {

    private final Student anna = new Student(1, "Анна");
    private final Student boris = new Student(2, "Борис");
    private final Course java = new Course(1, "Java");
    private final Course math = new Course(2, "Математика");

    @Test
    void devRejectsSecondStudentAndSecondCourse() {
        CourseRepository repository = new InMemoryCourseRepository();
        EnrollmentService service = service(repository, "dev", null);
        service.enroll(anna, java);
        IllegalStateException group = assertThrows(IllegalStateException.class, () -> service.enroll(boris, java));
        assertTrue(group.getMessage().contains("Лимит группы"));
        IllegalStateException courses = assertThrows(IllegalStateException.class, () -> service.enroll(anna, math));
        assertTrue(courses.getMessage().contains("Лимит дисциплин"));
        assertEquals(1, repository.countByCourse(java.getId()));
        assertEquals(1, repository.countByStudent(anna.getId()));
    }

    @Test
    void testAcceptsSecondStudentAndSecondCourse() {
        CourseRepository repository = new InMemoryCourseRepository();
        EnrollmentService service = service(repository, "test", null);
        service.enroll(anna, java);
        service.enroll(boris, java);
        service.enroll(anna, math);
        assertEquals(2, repository.countByCourse(java.getId()));
        assertEquals(2, repository.countByStudent(anna.getId()));
    }

    @Test
    void protectedChangeRequiresKeyAndChangesExistingRecord() {
        String key = UUID.randomUUID().toString();
        CourseRepository repository = new InMemoryCourseRepository();
        EnrollmentService service = service(repository, "dev", key);
        Enrollment enrollment = service.enroll(anna, java);
        assertThrows(SecurityException.class, () -> service.changeEnrollment(enrollment.getId(), math, null));
        assertThrows(SecurityException.class,
                () -> service.changeEnrollment(enrollment.getId(), math, UUID.randomUUID().toString()));
        assertTrue(service.isEnrolled(anna, java));
        Enrollment changed = service.changeEnrollment(enrollment.getId(), math, key);
        assertEquals(enrollment.getId(), changed.getId());
        assertFalse(service.isEnrolled(anna, java));
        assertTrue(service.isEnrolled(anna, math));
        assertEquals(1, repository.countByStudent(anna.getId()));
    }

    @Test
    void protectedChangeRespectsGroupLimit() {
        String key = UUID.randomUUID().toString();
        CourseRepository repository = new InMemoryCourseRepository();
        EnrollmentService service = service(repository, "dev", key);
        Enrollment enrollment = service.enroll(anna, java);
        service.enroll(boris, math);
        assertThrows(IllegalStateException.class, () -> service.changeEnrollment(enrollment.getId(), math, key));
        assertTrue(service.isEnrolled(anna, java));
    }

    @Test
    void protectedChangeDisabledWhenSecretNotConfigured() {
        CourseRepository repository = new InMemoryCourseRepository();
        EnrollmentService service = service(repository, "dev", null);
        Enrollment enrollment = service.enroll(anna, java);
        assertThrows(SecurityException.class,
                () -> service.changeEnrollment(enrollment.getId(), math, UUID.randomUUID().toString()));
        assertTrue(service.isEnrolled(anna, java));
    }

    private EnrollmentService service(CourseRepository repository, String environment, String key) {
        ApplicationConfig config = ApplicationConfig.load(Path.of("config", environment + ".properties"));
        return new EnrollmentService(repository, new MetricsConfiguration(), config, key);
    }
}
