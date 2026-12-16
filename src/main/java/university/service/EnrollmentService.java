package university.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import university.config.ApplicationConfig;
import university.model.Course;
import university.model.Enrollment;
import university.model.Student;
import university.monitoring.MetricsConfiguration;
import university.repository.CourseRepository;

public class EnrollmentService {

    private static final Logger logger = LoggerFactory.getLogger(EnrollmentService.class);

    private final CourseRepository repository;
    private final MetricsConfiguration metrics;
    private final ApplicationConfig config;
    private final String adminToken;
    private int nextId = 1;

    public EnrollmentService(
            CourseRepository repository,
            MetricsConfiguration metrics,
            ApplicationConfig config,
            String adminToken
    ) {
        this.repository = repository;
        this.metrics = metrics;
        this.config = config;
        this.adminToken = adminToken;
    }

    /** Counts every attempt to enroll, including duplicate and limit errors. */
    public Enrollment enroll(Student student, Course course) {
        metrics.recordOperation();
        if (student == null || course == null) {
            metrics.recordError();
            logger.error("Enrollment failed: student or course is missing");
            throw new IllegalArgumentException("Нужно указать студента и курс");
        }
        if (isEnrolled(student, course)) {
            metrics.recordError();
            metrics.recordDuplicateEnrollment();
            logger.warn("Student {} is already enrolled in course {}", student.getName(), course.getTitle());
            throw new IllegalStateException("Студент уже записан на этот курс");
        }
        if (repository.countByCourse(course.getId()) >= config.maxGroupStudents()) {
            metrics.recordError();
            logger.warn("Enrollment rejected: group limit reached ({})", config.maxGroupStudents());
            throw new IllegalStateException("Лимит группы достигнут: " + config.maxGroupStudents());
        }
        if (repository.countByStudent(student.getId()) >= config.maxStudentCourses()) {
            metrics.recordError();
            logger.warn("Enrollment rejected: student course limit reached ({})", config.maxStudentCourses());
            throw new IllegalStateException("Лимит дисциплин студента достигнут: " + config.maxStudentCourses());
        }

        Enrollment enrollment = new Enrollment(nextId++, student, course);
        repository.save(enrollment);
        metrics.recordSuccessfulOperation();
        metrics.recordEnrollment();
        logger.info("Student {} successfully enrolled in course {}", student.getName(), course.getTitle());
        return enrollment;
    }

    public boolean isEnrolled(Student student, Course course) {
        if (student == null || course == null) {
            throw new IllegalArgumentException("Нужно указать студента и курс");
        }
        return repository.findByStudentAndCourse(student.getId(), course.getId()) != null;
    }

    /** An administrative change moves an existing enrollment to another course. */
    public Enrollment changeEnrollment(int enrollmentId, Course newCourse, String suppliedToken) {
        if (!authorized(suppliedToken)) {
            logger.warn("Administrative enrollment change denied");
            throw new SecurityException("Access denied: valid administrative key required");
        }
        Enrollment current = repository.findById(enrollmentId);
        if (current == null || newCourse == null) {
            throw new IllegalArgumentException("Учебная запись или новая дисциплина не найдена");
        }
        if (current.getCourse().getId() == newCourse.getId()) {
            throw new IllegalStateException("Запись уже относится к этой дисциплине");
        }
        if (isEnrolled(current.getStudent(), newCourse)) {
            throw new IllegalStateException("Студент уже записан на эту дисциплину");
        }
        if (repository.countByCourse(newCourse.getId()) >= config.maxGroupStudents()) {
            throw new IllegalStateException("Лимит группы достигнут: " + config.maxGroupStudents());
        }
        // Moving an existing enrollment does not increase the student's course count.
        Enrollment updated = new Enrollment(enrollmentId, current.getStudent(), newCourse);
        repository.replace(updated);
        logger.info("Administrative enrollment change completed: enrollment {}", enrollmentId);
        return updated;
    }

    private boolean authorized(String suppliedToken) {
        if (adminToken == null || adminToken.isBlank() || suppliedToken == null || suppliedToken.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                adminToken.getBytes(StandardCharsets.UTF_8),
                suppliedToken.getBytes(StandardCharsets.UTF_8)
        );
    }
}
