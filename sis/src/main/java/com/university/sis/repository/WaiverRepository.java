package com.university.sis.repository;

import com.university.sis.model.Waiver;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WaiverRepository extends JpaRepository<Waiver, Long> {
    List<Waiver> findByStudentId(String studentId);
    boolean existsByStudentIdAndCourseCode(String studentId, String courseCode);
}
