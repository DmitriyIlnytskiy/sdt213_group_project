package com.university.sis.repository;

import com.university.sis.model.Enrollment;
import com.university.sis.model.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {
    List<Enrollment> findByStudentId(String studentId);
    List<Enrollment> findByStudentIdAndStatus(String studentId, EnrollmentStatus status);
    List<Enrollment> findByCourseCodeAndStatus(String courseCode, EnrollmentStatus status);
    Optional<Enrollment> findFirstByStudentIdAndCourseCodeAndStatus(String studentId, String courseCode, EnrollmentStatus status);
    long countByCourseCodeAndStatus(String courseCode, EnrollmentStatus status);
}
