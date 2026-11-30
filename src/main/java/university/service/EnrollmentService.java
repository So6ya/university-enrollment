package university.service;

import java.util.List;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import university.model.Course;
import university.model.Enrollment;
import university.model.Student;
import university.monitoring.MetricsServer;
import university.repository.CourseRepository;
import university.repository.EnrollmentRepository;

public class EnrollmentService {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentService.class);

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    private final Counter totalOperationsCounter;
    private final Counter successOperationsCounter;
    private final Counter errorOperationsCounter;
    private final Timer operationDurationTimer;
    private final Counter duplicateEnrollmentCounter;

    public EnrollmentService(CourseRepository courseRepository,
                             EnrollmentRepository enrollmentRepository) {
        this(courseRepository, enrollmentRepository, MetricsServer.getRegistry());
    }

    public EnrollmentService(CourseRepository courseRepository,
                             EnrollmentRepository enrollmentRepository,
                             MeterRegistry registry) {
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;

        this.totalOperationsCounter = Counter.builder("application_operations_total")
                .description("Total number of enrollment operations")
                .register(registry);

        this.successOperationsCounter = Counter.builder("application_operations_success_total")
                .description("Number of successful student enrollments")
                .register(registry);

        this.errorOperationsCounter = Counter.builder("application_operations_error_total")
                .description("Number of failed enrollment operations")
                .register(registry);

        this.operationDurationTimer = Timer.builder("application_operation_duration_seconds")
                .description("Duration of enrollment operations")
                .register(registry);

        this.duplicateEnrollmentCounter = Counter.builder("university_duplicate_enrollment_total")
                .description("Number of duplicate student enrollment attempts")
                .register(registry);
    }

    public Enrollment enroll(Student student, Long courseId) {
        return operationDurationTimer.record(() -> {
            totalOperationsCounter.increment();
            log.info("Enrollment request received: student={}, courseId={}",
                    student == null ? null : student.getName(), courseId);

            Course course = courseRepository.findById(courseId)
                    .orElseThrow(() -> {
                        log.error("Enrollment failed: course not found, courseId={}", courseId);
                        errorOperationsCounter.increment();
                        return new NoSuchElementException("Course not found: " + courseId);
                    });

            if (enrollmentRepository.existsByStudentAndCourse(student, course)) {
                log.warn("Student {} is already enrolled in course id={}",
                        student.getName(), course.getId());
                errorOperationsCounter.increment();
                duplicateEnrollmentCounter.increment();
                throw new IllegalStateException("Student already enrolled in this course");
            }

            Enrollment enrollment = new Enrollment(student, course);
            enrollmentRepository.save(enrollment);
            log.info("Student {} successfully enrolled in course id={}",
                    student.getName(), course.getId());
            successOperationsCounter.increment();

            return enrollment;
        });
    }

    public List<Enrollment> getStudentEnrollments(Student student) {
        return enrollmentRepository.findByStudent(student);
    }

    public List<Enrollment> getCourseEnrollments(Course course) {
        return enrollmentRepository.findByCourse(course);
    }
}