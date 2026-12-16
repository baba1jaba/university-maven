package university.monitoring;

import io.micrometer.core.instrument.Counter;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;

/**
 * Creates application metrics and stores them in a Prometheus registry.
 */
public class MetricsConfiguration {

    private final PrometheusMeterRegistry registry;
    private final Counter operationsCounter;
    private final Counter successfulOperationsCounter;
    private final Counter errorOperationsCounter;
    private final Counter enrollmentsCounter;
    private final Counter duplicateEnrollmentsCounter;

    public MetricsConfiguration() {
        registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        operationsCounter = registry.counter("application.operations");
        successfulOperationsCounter =
                registry.counter("application.operations.success");
        errorOperationsCounter = registry.counter("application.operations.error");
        enrollmentsCounter = registry.counter("university.enrollments");
        duplicateEnrollmentsCounter =
                registry.counter("university.duplicate.enrollment.attempts");
    }

    public PrometheusMeterRegistry getRegistry() {
        return registry;
    }

    public void recordOperation() {
        operationsCounter.increment();
    }

    public void recordSuccessfulOperation() {
        successfulOperationsCounter.increment();
    }

    public void recordError() {
        errorOperationsCounter.increment();
    }

    public void recordEnrollment() {
        enrollmentsCounter.increment();
    }

    public void recordDuplicateEnrollment() {
        duplicateEnrollmentsCounter.increment();
    }
}
