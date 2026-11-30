package com.university.sis.repository;

import com.university.sis.model.Hold;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HoldRepository extends JpaRepository<Hold, Long> {
    List<Hold> findByStudentId(String studentId);
    List<Hold> findByStudentIdAndActiveTrue(String studentId);
}
