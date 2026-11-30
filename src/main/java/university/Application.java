package university;

import java.util.Scanner;

import university.model.Course;
import university.model.Student;
import university.monitoring.MetricsServer;
import university.repository.CourseRepository;
import university.repository.EnrollmentRepository;
import university.repository.InMemoryCourseRepository;
import university.repository.InMemoryEnrollmentRepository;
import university.service.EnrollmentService;

public final class Application {

    private static final int METRICS_PORT = 8081;

    private Application() {
    }

    public static void main(String[] args) throws Exception {
        MetricsServer.start(METRICS_PORT);

        CourseRepository courseRepository = new InMemoryCourseRepository();
        EnrollmentRepository enrollmentRepository = new InMemoryEnrollmentRepository();
        EnrollmentService enrollmentService = new EnrollmentService(courseRepository, enrollmentRepository);

        Course course = new Course(1L, "Java");
        courseRepository.save(course);

        Student rodya = new Student(1L, "Rodya");
        Student filya = new Student(2L, "Filya");

        enrollmentService.enroll(rodya, course.getId());
        System.out.println("Rodya enrolled in Course");

        try {
            enrollmentService.enroll(rodya, course.getId());
        } catch (IllegalStateException e) {
            System.out.println("Expected error: " + e.getMessage());
        }

        enrollmentService.enroll(filya, course.getId());
        System.out.println("Filya enrolled in Course");

        System.out.println("Students on course: " + enrollmentService.getCourseEnrollments(course).size());
        System.out.println("Metrics available at http://localhost:" + METRICS_PORT + "/metrics");
        System.out.println("Enter '<name> <id>' to enroll again (e.g. 'Rodya 1') or 'exit':");

        try (Scanner scanner = new Scanner(System.in)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.equalsIgnoreCase("exit")) {
                    break;
                }
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts.length == 2) {
                    long id = Math.abs(parts[0].hashCode() % 1000L) + 10L;
                    Student s = new Student(id, parts[0]);
                    long cId = Long.parseLong(parts[1]);
                    try {
                        enrollmentService.enroll(s, cId);
                        System.out.println("Enrolled " + parts[0] + " into course " + cId);
                    } catch (RuntimeException ex) {
                        System.out.println("Error: " + ex.getMessage());
                    }
                }
            }
        }
    }
}