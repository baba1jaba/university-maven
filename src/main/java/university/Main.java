package university;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import university.config.ApplicationConfig;
import university.model.Course;
import university.model.Enrollment;
import university.model.Student;
import university.monitoring.MetricsConfiguration;
import university.monitoring.UniversityHttpServer;
import university.repository.CourseRepository;
import university.repository.InMemoryCourseRepository;
import university.service.EnrollmentService;

public class Main {

    private static final Logger logger = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws IOException, InterruptedException {
        String configPath = System.getProperty("app.config", "config/dev.properties");
        try {
            if (configPath.isBlank()) {
                throw new IllegalArgumentException("app.config must not be empty");
            }
            ApplicationConfig config = ApplicationConfig.load(Path.of(configPath));
            String expectedEnvironment = System.getProperty("app.expectedEnvironment");
            if (expectedEnvironment != null && !expectedEnvironment.equals(config.environment())) {
                throw new IllegalArgumentException("Selected environment does not match app.environment");
            }
            logger.info("Configuration loaded: {}", configPath);
            logger.info("Environment: {}", config.environment());
            logger.info("Group limit: {}", config.maxGroupStudents());
            logger.info("Student course limit: {}", config.maxStudentCourses());
            run(args, config);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException exception) {
            logger.error("Application rejected: {}", exception.getMessage());
            System.exit(1);
        }
    }

    private static void run(String[] args, ApplicationConfig config) throws IOException, InterruptedException {
        if (args.length == 1 && "--check-config".equals(args[0])) {
            logger.info("Configuration check successful");
            return;
        }
        MetricsConfiguration metrics = new MetricsConfiguration();
        CourseRepository repository = new InMemoryCourseRepository();
        String adminToken = System.getenv("APP_ADMIN_TOKEN");
        EnrollmentService service = new EnrollmentService(repository, metrics, config, adminToken);

        Map<Integer, Student> students = Map.of(
                1, new Student(1, "Анна Смирнова"),
                2, new Student(2, "Борис Козлов")
        );
        Map<Integer, Course> courses = Map.of(
                1, new Course(1, "Программирование на Java"),
                2, new Course(2, "Математика")
        );

        if (args.length == 1 && "--check-config-and-admin".equals(args[0])) {
            verifyAdmin(service, repository, students.get(1), courses.get(1), courses.get(2), adminToken);
            return;
        }
        if (args.length != 0) {
            throw new IllegalArgumentException("Unknown application argument");
        }

        int port = Integer.parseInt(System.getProperty("server.port", "8081"));
        UniversityHttpServer server = new UniversityHttpServer(port, metrics, service, students, courses);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
        logger.info("University application started on port {}", port);
        logger.info("Metrics endpoint: http://localhost:{}/metrics", port);
        logger.info("Enrollment endpoint: http://localhost:{}/enroll?studentId=1&courseId=1", port);
        logger.info("Press Ctrl+C to stop the application");
        new CountDownLatch(1).await();
    }

    private static void verifyAdmin(
            EnrollmentService service,
            CourseRepository repository,
            Student student,
            Course original,
            Course replacement,
            String token
    ) {
        if (token == null || token.isBlank()) {
            throw new SecurityException("APP_ADMIN_TOKEN is not configured");
        }
        Enrollment enrollment = service.enroll(student, original);
        try {
            service.changeEnrollment(enrollment.getId(), replacement, null);
            throw new IllegalStateException("Administrative operation allowed without a key");
        } catch (SecurityException expected) {
            logger.info("Administrative access without key correctly rejected");
        }
        service.changeEnrollment(enrollment.getId(), replacement, token);
        if (repository.findById(enrollment.getId()).getCourse().getId() != replacement.getId()) {
            throw new IllegalStateException("Administrative change did not update the enrollment");
        }
        logger.info("Configuration check successful; protected enrollment change verified");
    }
}
