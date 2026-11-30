package com.university.sis.config;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import com.university.sis.security.PasswordHasher;
import com.university.sis.service.TranscriptService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Loads demo data into an empty database. The data matches the screens in the Phase I user guide
 * and the scenarios in the Phase II test plan (students 10452 and 55412, courses CS-301, SE-202 ...).
 *
 * Demo logins (change these before any real deployment):
 *   students: 10452, 55412, 20001   password: student123
 *   admin:    admin                 password: admin123
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private final StudentRepository students;
    private final AdminRepository admins;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final HoldRepository holds;
    private final WaitlistEntryRepository waitlist;
    private final TranscriptService transcripts;
    private final String currentTerm;

    public DataSeeder(StudentRepository students, AdminRepository admins, CourseRepository courses,
                      EnrollmentRepository enrollments, HoldRepository holds, WaitlistEntryRepository waitlist,
                      TranscriptService transcripts, @Value("${sis.term.current:Fall 2026}") String currentTerm) {
        this.students = students;
        this.admins = admins;
        this.courses = courses;
        this.enrollments = enrollments;
        this.holds = holds;
        this.waitlist = waitlist;
        this.transcripts = transcripts;
        this.currentTerm = currentTerm;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (students.count() > 0) return;

        // ---- accounts
        String studentPw = PasswordHasher.hash("student123");
        Student john = new Student("10452", "John Doe", "john.doe@university.edu", "BS Software Engineering", "Dr. Melnyk", "Good Standing");
        Student dmitry = new Student("55412", "Dmitry Ilnytskiy", "dmitry.ilnytskiy@university.edu", "BS Software Engineering & AI", "Dr. Bondar", "Good Standing");
        Student anna = new Student("20001", "Anna Koval", "anna.koval@university.edu", "BS Computer Science", "Dr. Petrenko", "Good Standing");
        for (Student s : List.of(john, dmitry, anna)) s.setPasswordHash(studentPw);
        students.saveAll(List.of(john, dmitry, anna));

        Admin admin = new Admin("admin", "Academic Administrator", "REGISTRAR");
        admin.setPasswordHash(PasswordHasher.hash("admin123"));
        admins.save(admin);

        // ---- past courses (transcript history)
        past("SE-101", "Intro to Software Engineering", "Software Engineering", 4, CourseCategory.CORE, "Fall 2024");
        past("MATH-101", "Calculus I", "Mathematics", 4, CourseCategory.CORE, "Fall 2024");
        past("CS-101", "Programming Fundamentals", "Computer Science", 4, CourseCategory.CORE, "Fall 2024");
        past("ENG-101", "Academic Writing", "Humanities", 3, CourseCategory.GEN_ED, "Fall 2024");
        past("HIST-101", "World History", "Humanities", 3, CourseCategory.GEN_ED, "Fall 2024");
        past("PHIL-101", "Critical Thinking", "Humanities", 3, CourseCategory.GEN_ED, "Fall 2024");
        past("CS-201", "Data Structures", "Computer Science", 4, CourseCategory.CORE, "Spring 2025");
        past("MATH-201", "Discrete Mathematics", "Mathematics", 4, CourseCategory.CORE, "Spring 2025");
        past("CS-210", "Computer Architecture", "Computer Science", 4, CourseCategory.CORE, "Spring 2025");
        past("ECON-101", "Microeconomics", "Social Sciences", 3, CourseCategory.GEN_ED, "Spring 2025");
        past("ART-110", "Design Thinking", "Arts", 3, CourseCategory.ELECTIVE, "Spring 2025");
        past("SE-220", "Requirements Engineering", "Software Engineering", 4, CourseCategory.CORE, "Fall 2025");
        past("CS-220", "Operating Systems", "Computer Science", 4, CourseCategory.CORE, "Fall 2025");
        past("MATH-220", "Probability & Statistics", "Mathematics", 4, CourseCategory.CORE, "Fall 2025");
        past("SOC-101", "Introduction to Sociology", "Social Sciences", 3, CourseCategory.GEN_ED, "Fall 2025");
        past("WEB-200", "Web Development", "Software Engineering", 4, CourseCategory.ELECTIVE, "Fall 2025");
        past("CS-230", "Computer Networks", "Computer Science", 4, CourseCategory.CORE, "Spring 2026");
        past("SE-230", "Software Project Management", "Software Engineering", 4, CourseCategory.CORE, "Spring 2026");
        past("MATH-230", "Linear Algebra", "Mathematics", 4, CourseCategory.CORE, "Spring 2026");
        past("PSY-101", "Introduction to Psychology", "Social Sciences", 3, CourseCategory.GEN_ED, "Spring 2026");
        past("MOB-210", "Mobile Development", "Software Engineering", 4, CourseCategory.ELECTIVE, "Spring 2026");
        past("UX-210", "UX Design", "Software Engineering", 4, CourseCategory.ELECTIVE, "Spring 2026");
        past("BUS-150", "Entrepreneurship", "Business", 3, CourseCategory.ELECTIVE, "Spring 2026");

        // ---- current term offerings (enrolledSeats includes students outside this demo data)
        offer("CS-301", "Advanced Java", "Dr. Petrenko", "Computer Science", 4, CourseCategory.ELECTIVE, 30, 27, "Mon/Wed", "14:00-15:20", "A-102", List.of("CS-201", "MATH-101"),
                "Advanced Java programming: concurrency, streams and Spring basics.");
        offer("SE-202", "Algorithms & Data Structures II", "Dr. Kovalenko", "Software Engineering", 5, CourseCategory.CORE, 30, 29, "Tue/Thu", "10:00-11:20", "B-305", List.of("SE-101"),
                "Graph algorithms, dynamic programming and advanced data structures. Uses Java.");
        offer("DB-310", "Databases", "Dr. Shevchenko", "Computer Science", 4, CourseCategory.CORE, 30, 30, "Fri", "09:00-12:00", "C-201", List.of("CS-201"),
                "Relational modelling, SQL and transactions.");
        offer("AI-401", "Machine Learning", "Dr. Bondar", "AI", 4, CourseCategory.ELECTIVE, 30, 17, "Tue/Thu", "13:00-14:20", "C-110", List.of("MATH-101"),
                "Supervised and unsupervised learning with Python.");
        offer("SE-210", "Software Design", "Dr. Melnyk", "Software Engineering", 4, CourseCategory.CORE, 30, 10, "Mon/Wed", "10:00-11:20", "B-204", List.of("SE-101"),
                "Design patterns and UML modelling.");
        offer("SE-215", "Software Testing", "Dr. Melnyk", "Software Engineering", 4, CourseCategory.CORE, 30, 10, "Mon/Wed", "10:30-11:50", "B-210", List.of("SE-101"),
                "Unit, integration and functional testing with JUnit.");
        offer("CS-401", "Distributed Systems", "Dr. Petrenko", "Computer Science", 4, CourseCategory.ELECTIVE, 30, 20, "Fri", "13:00-16:00", "A-105", List.of("CS-301"),
                "Consensus, replication and fault tolerance.");

        // ---- John Doe: 84 earned credits (Core 48, Electives 18, Gen Ed 18), 8 in progress
        completed("10452", "Fall 2024", "SE-101", "A", "MATH-101", "B+", "CS-101", "A", "ENG-101", "A-", "HIST-101", "B+", "PHIL-101", "A");
        completed("10452", "Spring 2025", "CS-201", "A", "MATH-201", "B", "CS-210", "B+", "ECON-101", "A-", "ART-110", "A");
        completed("10452", "Fall 2025", "SE-220", "A-", "CS-220", "B+", "MATH-220", "A-", "SOC-101", "A", "WEB-200", "A");
        completed("10452", "Spring 2026", "CS-230", "B+", "SE-230", "A-", "MATH-230", "B", "PSY-101", "A-", "MOB-210", "A-", "UX-210", "B+", "BUS-150", "A");
        enrolled("10452", "SE-210", "AI-401");

        // ---- Dmitry Ilnytskiy: has two active holds, enrolled in SE-202
        completed("55412", "Fall 2024", "SE-101", "A", "MATH-101", "A", "CS-101", "A-", "ENG-101", "B+");
        completed("55412", "Spring 2025", "CS-201", "A");
        enrolled("55412", "SE-210", "SE-202");
        Hold fine = new Hold("55412", "Financial", "Library fine: $15.00");
        fine.placeHold("admin");
        Hold advising = new Hold("55412", "Academic", "Advising meeting required");
        advising.placeHold("admin");
        holds.saveAll(List.of(fine, advising));

        // ---- Anna Koval: first on the SE-202 waitlist, John second (as in the user guide)
        completed("20001", "Fall 2025", "SE-101", "A", "MATH-101", "B", "CS-101", "B+");
        waitlist.save(new WaitlistEntry("SE-202", "20001", 1));
        waitlist.save(new WaitlistEntry("SE-202", "10452", 2));

        for (Student s : List.of(john, dmitry, anna)) transcripts.buildTranscript(s.getId());
    }

    private void past(String code, String title, String dept, double credits, CourseCategory cat, String term) {
        Course c = new Course();
        c.setCode(code);
        c.setTitle(title);
        c.setDepartment(dept);
        c.setCredits(credits);
        c.setCategory(cat);
        c.setTerm(term);
        c.setMaxSeats(30);
        c.setInstructor("Staff");
        c.setDescription(title);
        courses.save(c);
    }

    private void offer(String code, String title, String instructor, String dept, double credits, CourseCategory cat,
                       int max, int enrolledOthers, String days, String time, String room, List<String> prereqs, String description) {
        Course c = new Course();
        c.setCode(code);
        c.setTitle(title);
        c.setInstructor(instructor);
        c.setDepartment(dept);
        c.setCredits(credits);
        c.setCategory(cat);
        c.setMaxSeats(max);
        c.setEnrolledSeats(enrolledOthers);
        c.setDays(days);
        c.setTime(time);
        c.setRoom(room);
        c.setTerm(currentTerm);
        c.setPrerequisites(prereqs);
        c.setDescription(description);
        courses.save(c);
    }

    /** completed(studentId, term, code1, grade1, code2, grade2, ...) */
    private void completed(String studentId, String term, String... codeGradePairs) {
        for (int i = 0; i < codeGradePairs.length; i += 2) {
            enrollments.save(new Enrollment(studentId, codeGradePairs[i], term, EnrollmentStatus.COMPLETED, codeGradePairs[i + 1]));
        }
    }

    /** Current-term enrollments; each one also takes a seat. */
    private void enrolled(String studentId, String... codes) {
        for (String code : codes) {
            Course c = courses.findById(code).orElseThrow();
            c.incrementEnrollment();
            enrollments.save(new Enrollment(studentId, code, currentTerm, EnrollmentStatus.ENROLLED, null));
        }
    }
}
