package university.monitoring;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import university.model.Course;
import university.model.Enrollment;
import university.model.Student;
import university.service.EnrollmentService;

/**
 * Exposes Prometheus metrics and a simple endpoint for enrollment operations.
 */
public class UniversityHttpServer {

    private final HttpServer server;
    private final ExecutorService executor;
    private final MetricsConfiguration metrics;
    private final EnrollmentService enrollmentService;
    private final Map<Integer, Student> students;
    private final Map<Integer, Course> courses;

    public UniversityHttpServer(
            int port,
            MetricsConfiguration metrics,
            EnrollmentService enrollmentService,
            Map<Integer, Student> students,
            Map<Integer, Course> courses
    ) throws IOException {
        this.metrics = metrics;
        this.enrollmentService = enrollmentService;
        this.students = students;
        this.courses = courses;
        server = HttpServer.create(new InetSocketAddress(port), 0);
        executor = Executors.newSingleThreadExecutor();
        server.setExecutor(executor);
        server.createContext("/metrics", this::handleMetrics);
        server.createContext("/enroll", this::handleEnrollment);
        server.createContext("/enroll/change", this::handleChangeEnrollment);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    private void handleMetrics(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Only GET requests are supported.");
            return;
        }

        exchange.getResponseHeaders().set(
                "Content-Type",
                "text/plain; version=0.0.4; charset=utf-8"
        );
        sendResponse(exchange, 200, metrics.getRegistry().scrape());
    }

    private void handleEnrollment(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Only GET requests are supported.");
            return;
        }

        Map<String, String> parameters = parseQuery(
                exchange.getRequestURI().getRawQuery()
        );

        int studentId;
        int courseId;
        try {
            studentId = Integer.parseInt(parameters.getOrDefault("studentId", ""));
            courseId = Integer.parseInt(parameters.getOrDefault("courseId", ""));
        } catch (NumberFormatException exception) {
            sendResponse(
                    exchange,
                    400,
                    "Specify integer studentId and courseId parameters."
            );
            return;
        }

        Student student = students.get(studentId);
        Course course = courses.get(courseId);
        try {
            Enrollment enrollment = enrollmentService.enroll(student, course);
            sendResponse(exchange, 200, "Enrollment created: " + enrollment);
        } catch (IllegalStateException exception) {
            sendResponse(exchange, 409, exception.getMessage());
        } catch (IllegalArgumentException exception) {
            sendResponse(exchange, 400, exception.getMessage());
        }
    }

    private void handleChangeEnrollment(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Only POST requests are supported.");
            return;
        }
        Map<String, String> parameters = parseQuery(exchange.getRequestURI().getRawQuery());
        try {
            int enrollmentId = Integer.parseInt(parameters.getOrDefault("enrollmentId", ""));
            int courseId = Integer.parseInt(parameters.getOrDefault("courseId", ""));
            String token = exchange.getRequestHeaders().getFirst("X-Admin-Token");
            Enrollment updated = enrollmentService.changeEnrollment(enrollmentId, courses.get(courseId), token);
            sendResponse(exchange, 200, "Enrollment changed: " + updated);
        } catch (SecurityException exception) {
            sendResponse(exchange, 403, exception.getMessage());
        } catch (NumberFormatException exception) {
            sendResponse(exchange, 400, "Specify integer enrollmentId and courseId parameters.");
        } catch (IllegalStateException exception) {
            sendResponse(exchange, 409, exception.getMessage());
        } catch (IllegalArgumentException exception) {
            sendResponse(exchange, 400, exception.getMessage());
        }
    }

    private Map<String, String> parseQuery(String query) {
        Map<String, String> parameters = new HashMap<>();
        if (query == null || query.isBlank()) {
            return parameters;
        }

        for (String parameter : query.split("&")) {
            String[] pair = parameter.split("=", 2);
            String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = pair.length > 1
                    ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8)
                    : "";
            parameters.put(key, value);
        }
        return parameters;
    }

    private void sendResponse(
            HttpExchange exchange,
            int statusCode,
            String response
    ) throws IOException {
        if (!exchange.getResponseHeaders().containsKey("Content-Type")) {
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        }

        byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, responseBytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(responseBytes);
        }
    }
}
