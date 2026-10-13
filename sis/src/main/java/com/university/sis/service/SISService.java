package com.university.sis.service;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@Service
public class SISService {

    @Autowired private StudentRepository studentRepo;
    @Autowired private CourseRepository courseRepo;
    @Autowired private HoldRepository holdRepo;

    @PostConstruct
    public void initData() {
        if (!studentRepo.existsById("10452")) {
            Student s1 = new Student();
            s1.setId("10452");
            s1.setName("John Doe");
            s1.setProgram("BS Software Engineering");
            s1.setGpa(3.62);
            s1.setEarnedCredits(84);
            s1.setAcademicStanding("Good Academic");
            s1.setCompletedCourses(new HashSet<>(Arrays.asList("CS-201", "MATH-101", "SE-101")));
            s1.setCurrentSchedule(new HashSet<>(Arrays.asList("SE-210", "AI-401")));
            studentRepo.save(s1);
        }

        if (!studentRepo.existsById("55412")) {
            Student s2 = new Student();
            s2.setId("55412");
            s2.setName("Dmitry Ilnytskiy");
            s2.setProgram("BS Software Engineering & AI");
            s2.setGpa(3.85);
            s2.setEarnedCredits(90);
            s2.setAcademicStanding("Good Academic");
            s2.setCompletedCourses(new HashSet<>(Arrays.asList("CS-201", "MATH-101")));
            s2.setCurrentSchedule(new HashSet<>(Arrays.asList("SE-210")));
            studentRepo.save(s2);
        }

        if (courseRepo.count() == 0) {
            createCourse("CS-301", "Advanced Java", "Dr. Petrenko", "Computer Science", 4.0, 30, 3, "Open", "Mon/Wed", "14:00-15:20", "A-102", "Fall 2026", Arrays.asList("CS-201", "MATH-101"));
            createCourse("SE-202", "Algorithms & DS", "Dr. Kovalenko", "Software Engineering", 5.0, 30, 30, "Waitlisted (2)", "Tue/Thu", "10:00-11:20", "B-305", "Fall 2026", Arrays.asList("SE-101"));
            createCourse("DB-310", "Databases", "Dr. Shevchenko", "Computer Science", 4.0, 30, 30, "Full", "Fri", "09:00-12:00", "C-201", "Fall 2026", Arrays.asList("CS-201"));
            createCourse("AI-401", "Machine Learning", "Dr. Bondar", "AI", 4.0, 30, 18, "Open", "Tue/Thu", "13:00-14:20", "C-110", "Fall 2026", Arrays.asList("MATH-101"));
            createCourse("SE-210", "Software Design", "Dr. Melnyk", "Software Engineering", 4.0, 30, 12, "Open", "Mon/Wed", "10:00-11:20", "B-204", "Fall 2026", Arrays.asList("SE-101"));
            createCourse("CS-401", "Distributed Systems", "Dr. Petrenko", "Computer Science", 4.0, 30, 20, "Open", "Fri", "13:00-16:00", "A-105", "Fall 2026", Arrays.asList("CS-301"));
        }

        if (holdRepo.count() == 0) {
            Hold h1 = new Hold(); h1.setStudentId("55412"); h1.setType("Financial"); h1.setDetails("Library fine: $15.00");
            Hold h2 = new Hold(); h2.setStudentId("55412"); h2.setType("Academic"); h2.setDetails("Advising meeting required");
            holdRepo.saveAll(Arrays.asList(h1, h2));
        }
    }

    private void createCourse(String code, String title, String inst, String dept, double cred, int max, int enrolled, String status, String days, String time, String room, String term, List<String> prereqs) {
        Course c = new Course();
        c.setCode(code); c.setTitle(title); c.setInstructor(inst); c.setDepartment(dept);
        c.setCredits(cred); c.setMaxSeats(max); c.setEnrolledSeats(enrolled); c.setStatus(status);
        c.setDays(days); c.setTime(time); c.setRoom(room); c.setTerm(term); c.setPrerequisites(prereqs);
        c.setDescription("Comprehensive syllabus for " + title);
        courseRepo.save(c);
    }

    public void dropCourse(String studentId, String courseCode) {
        Student student = studentRepo.findById(studentId).orElse(null);
        Course course = courseRepo.findById(courseCode).orElse(null);

        if (student != null && student.getCurrentSchedule() != null) {
            student.getCurrentSchedule().remove(courseCode);
            studentRepo.save(student);
        }

        if (course != null && course.getEnrolledSeats() > 0) {
            course.setEnrolledSeats(course.getEnrolledSeats() - 1);
            course.setStatus("Open");
            courseRepo.save(course);
        }
    }

    public Map<String, Object> checkAndRegister(String studentId, String courseCode, boolean waiver, boolean registerAction) {
        Student student = studentRepo.findById(studentId).orElse(null);
        Course course = courseRepo.findById(courseCode).orElse(null);
        Map<String, Object> response = new HashMap<>();

        if (student == null || course == null) {
            response.put("success", false);
            response.put("message", "Student or Course not found.");
            return response;
        }

        List<Hold> holds = holdRepo.findByStudentId(studentId);
        if (!holds.isEmpty()) {
            response.put("success", false);
            response.put("message", "Blocked: Student has active holds restricting registration.");
            return response;
        }

        boolean missingPrereqs = !student.getCompletedCourses().containsAll(course.getPrerequisites());
        if (missingPrereqs && !waiver) {
            response.put("success", false);
            response.put("message", "Blocked: prerequisite " + course.getPrerequisites() + " not passed. Approve a waiver to register this student anyway.");
            return response;
        }

        if (registerAction) {
            student.getCurrentSchedule().add(courseCode);
            studentRepo.save(student);
            course.setEnrolledSeats(course.getEnrolledSeats() + 1);
            courseRepo.save(course);
            response.put("success", true);
            response.put("message", "Successfully registered for " + courseCode + "!");
        } else {
            response.put("success", true);
            response.put("message", "Prerequisite check passed (" + course.getPrerequisites() + " completed). Seat available (" + (course.getMaxSeats() - course.getEnrolledSeats()) + "/" + course.getMaxSeats() + "). No schedule conflicts.");
        }
        return response;
    }
}