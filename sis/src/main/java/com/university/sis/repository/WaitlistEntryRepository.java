package com.university.sis.repository;

import com.university.sis.model.WaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {
    List<WaitlistEntry> findByCourseCodeOrderByPosition(String courseCode);
    List<WaitlistEntry> findByStudentId(String studentId);
    Optional<WaitlistEntry> findByCourseCodeAndStudentId(String courseCode, String studentId);
    long countByCourseCode(String courseCode);
}
