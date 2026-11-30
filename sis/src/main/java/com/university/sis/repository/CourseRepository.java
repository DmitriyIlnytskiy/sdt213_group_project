package com.university.sis.repository;

import com.university.sis.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CourseRepository extends JpaRepository<Course, String> {
    List<Course> findByTermAndArchivedFalseOrderByCode(String term);
}
