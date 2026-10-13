package com.university.sis.controller;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import com.university.sis.service.SISService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sis")
@CrossOrigin(origins = "*")
public class SISController {

    @Autowired private StudentRepository studentRepo;
    @Autowired private CourseRepository courseRepo;
    @Autowired private HoldRepository holdRepo;
    @Autowired private SISService sisService;

    @GetMapping("/student/{id}")
    public ResponseEntity<Student> getStudent(@PathVariable String id) {
        return studentRepo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/courses")
    public List<Course> getCourses(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department) {
        List<Course> all = courseRepo.findAll();
        return all.stream().filter(c -> {
            boolean matchSearch = (search == null || search.trim().isEmpty()) ||
                    c.getCode().toLowerCase().contains(search.toLowerCase()) ||
                    c.getTitle().toLowerCase().contains(search.toLowerCase()) ||
                    c.getInstructor().toLowerCase().contains(search.toLowerCase());
            boolean matchDept = (department == null || department.equals("All departments") || department.equals("All departments[cite: 3]")) ||
                    c.getDepartment().equalsIgnoreCase(department);
            return matchSearch && matchDept;
        }).toList();
    }

    @GetMapping("/holds/{studentId}")
    public List<Hold> getHolds(@PathVariable String studentId) {
        return holdRepo.findByStudentId(studentId);
    }

    @DeleteMapping("/holds/{id}")
    public void deleteHold(@PathVariable Long id) {
        holdRepo.deleteById(id);
    }

    @PostMapping("/holds")
    public Hold createHold(@RequestBody Hold hold) {
        return holdRepo.save(hold);
    }

    @PostMapping("/check-prereq")
    public ResponseEntity<Map<String, Object>> checkPrereq(
            @RequestParam String studentId,
            @RequestParam String courseCode,
            @RequestParam(defaultValue = "false") boolean waiver) {
        return ResponseEntity.ok(sisService.checkAndRegister(studentId, courseCode, waiver, false));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestParam String studentId,
            @RequestParam String courseCode,
            @RequestParam(defaultValue = "false") boolean waiver) {
        return ResponseEntity.ok(sisService.checkAndRegister(studentId, courseCode, waiver, true));
    }

    @PostMapping("/courses")
    public Course createCourse(@RequestBody Course course) {
        return courseRepo.save(course);
    }

    @PutMapping("/courses/{code}")
    public ResponseEntity<Course> updateCourse(@PathVariable String code, @RequestBody Course updated) {
        return courseRepo.findById(code).map(course -> {
            course.setTitle(updated.getTitle());
            course.setDepartment(updated.getDepartment());
            course.setCredits(updated.getCredits());
            course.setMaxSeats(updated.getMaxSeats());
            course.setDescription(updated.getDescription());
            course.setInstructor(updated.getInstructor());
            return ResponseEntity.ok(courseRepo.save(course));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/courses/{code}")
    public void deleteCourse(@PathVariable String code) {
        courseRepo.deleteById(code);
    }

    @PostMapping("/drop")
    public ResponseEntity<Void> dropCourse(@RequestParam String studentId, @RequestParam String courseCode) {
        sisService.dropCourse(studentId, courseCode);
        return ResponseEntity.ok().build();
    }
}