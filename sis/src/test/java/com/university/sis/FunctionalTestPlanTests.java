package com.university.sis;

import com.university.sis.controller.CourseController;
import com.university.sis.model.*;
import com.university.sis.repository.*;
import com.university.sis.security.AuthSession;
import com.university.sis.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 * Automated versions of the functional test cases TC-SIS-01 .. TC-SIS-10 from the Phase II
 * test plan, plus edge cases. Runs against the seeded demo data in an in-memory H2 database;
 * each test is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class FunctionalTestPlanTests {

    @Autowired RegistrationService registration;
    @Autowired AdminService admin;
    @Autowired TranscriptService transcripts;
    @Autowired DegreeAuditEngine degreeAudit;
    @Autowired CourseController catalog;
    @Autowired TermSettings termSettings;
    @Autowired CourseRepository courses;
    @Autowired EnrollmentRepository enrollments;
    @Autowired HoldRepository holds;
    @Autowired WaitlistEntryRepository waitlist;
    @Autowired NotificationRepository notifications;

    private static final AuthSession JOHN = new AuthSession("10452", AuthSession.Role.STUDENT, "John Doe", Instant.now().plusSeconds(3600));

    @Test
    @DisplayName("TC-SIS-01 Course catalog browsing and search filter")
    void tc01_catalogSearch() {
        List<Map<String, Object>> result = catalog.search("Java", "Computer Science", true, JOHN);
        assertThat(result).extracting(m -> m.get("code")).containsExactly("CS-301");

        // Open-only hides full courses; no match returns an empty list
        assertThat(catalog.search("", "", true, JOHN)).extracting(m -> m.get("code")).doesNotContain("DB-310", "SE-202");
        assertThat(catalog.search("no-such-course", "", false, JOHN)).isEmpty();
    }

    @Test
    @DisplayName("TC-SIS-02 Prerequisite check validation failure")
    void tc02_prerequisiteBlocks() {
        assertThatThrownBy(() -> registration.processRegistration("10452", "CS-401", "10452"))
                .isInstanceOf(SisException.class)
                .hasMessage("Registration blocked: Prerequisite CS-301 not passed.");
        assertThat(registration.isEnrolled("10452", "CS-401")).isFalse();
    }

    @Test
    @DisplayName("TC-SIS-03 Prerequisite waiver approval")
    void tc03_waiverAllowsRegistration() {
        admin.approveWaiver("10452", "CS-401", "Industry experience", "admin");
        Enrollment e = registration.processRegistration("10452", "CS-401", "10452");
        assertThat(e.getStatus()).isEqualTo(EnrollmentStatus.ENROLLED);
    }

    @Test
    @DisplayName("TC-SIS-04 Active account hold blocks registration and official transcript")
    void tc04_holdBlocks() {
        assertThatThrownBy(() -> registration.processRegistration("55412", "CS-301", "55412"))
                .isInstanceOf(SisException.class)
                .hasMessageStartingWith("Action restricted due to active account hold.");
        assertThatThrownBy(() -> transcripts.renderTranscriptHtml("55412", true, "55412"))
                .hasMessage("Official transcript release restricted by active hold.");
        // The unofficial copy is still available
        assertThat(transcripts.renderTranscriptHtml("55412", false, "55412")).contains("UNOFFICIAL");
    }

    @Test
    @DisplayName("TC-SIS-05 Administrative hold removal")
    void tc05_liftHoldUnblocks() {
        for (Hold h : holds.findByStudentIdAndActiveTrue("55412")) admin.liftHold(h.getId(), "admin");

        assertThat(holds.findByStudentIdAndActiveTrue("55412")).isEmpty();
        assertThat(holds.findByStudentId("55412")).hasSize(2).allMatch(h -> "admin".equals(h.getLiftedBy()));
        assertThat(registration.processRegistration("55412", "CS-301", "55412").getStatus()).isEqualTo(EnrollmentStatus.ENROLLED);
        assertThat(transcripts.renderTranscriptHtml("55412", true, "55412")).contains("OFFICIAL ACADEMIC TRANSCRIPT");
    }

    @Test
    @DisplayName("TC-SIS-06 Schedule conflict detection")
    void tc06_scheduleConflict() {
        // John takes SE-210 Mon/Wed 10:00-11:20; SE-215 meets Mon/Wed 10:30-11:50
        assertThat(registration.checkScheduleConflict("10452", "SE-215")).isTrue();
        assertThatThrownBy(() -> registration.processRegistration("10452", "SE-215", "10452"))
                .hasMessageContaining("schedule conflict with SE-210");
        assertThat(registration.isEnrolled("10452", "SE-215")).isFalse();
    }

    @Test
    @DisplayName("TC-SIS-07 Course drop and seat liberation")
    void tc07_dropFreesSeat() {
        int before = courses.findById("SE-210").orElseThrow().getEnrolledSeats();
        registration.processDrop("10452", "SE-210", "10452");

        assertThat(courses.findById("SE-210").orElseThrow().getEnrolledSeats()).isEqualTo(before - 1);
        assertThat(registration.isEnrolled("10452", "SE-210")).isFalse();
        assertThat(enrollments.findByStudentIdAndStatus("10452", EnrollmentStatus.DROPPED))
                .extracting(Enrollment::getCourseCode).contains("SE-210");
    }

    @Test
    @DisplayName("TC-SIS-08 Automatic waitlist promotion")
    void tc08_waitlistPromotion() {
        // SE-202 is full (30/30). Waitlist: 20001 at position 1, 10452 at position 2.
        assertThat(courses.findById("SE-202").orElseThrow().isFull()).isTrue();

        registration.processDrop("55412", "SE-202", "55412");

        assertThat(registration.isEnrolled("20001", "SE-202")).isTrue();
        assertThat(courses.findById("SE-202").orElseThrow().isFull()).isTrue();
        assertThat(waitlist.findByCourseCodeOrderByPosition("SE-202"))
                .singleElement()
                .satisfies(w -> {
                    assertThat(w.getStudentId()).isEqualTo("10452");
                    assertThat(w.getPosition()).isEqualTo(1);
                });
        assertThat(notifications.findByStudentIdOrderByCreatedAtDesc("20001"))
                .anyMatch(n -> n.getMessage().contains("SE-202"));
    }

    @Test
    @DisplayName("TC-SIS-09 Academic transcript and degree audit progress")
    void tc09_transcriptAndDegreeAudit() {
        Transcript t = transcripts.buildTranscript("10452");
        assertThat(t.getCumulativeGpa()).isEqualTo(3.62);
        assertThat(t.getTotalEarnedCredits()).isEqualTo(84);
        assertThat(t.getInProgressCredits()).isEqualTo(8);

        DegreeAuditEngine.DegreeProgress p = degreeAudit.evaluateProgress("10452");
        assertThat(p.totalCompleted()).isEqualTo(84);
        assertThat(p.totalInProgress()).isEqualTo(8);
        assertThat(p.totalRemaining()).isEqualTo(28);
        assertThat(p.rows()).extracting(DegreeAuditEngine.Row::completed).containsExactly(48, 18, 18);
    }

    @Test
    @DisplayName("TC-SIS-10 Administrative course catalog configuration")
    void tc10_courseConfiguration() {
        Course edit = copyOf(courses.findById("AI-401").orElseThrow());
        edit.setMaxSeats(40);
        edit.setPrerequisites(List.of("MATH-101", "MATH-220"));
        admin.updateCourse("AI-401", edit, "admin");

        Course saved = courses.findById("AI-401").orElseThrow();
        assertThat(saved.getMaxSeats()).isEqualTo(40);
        assertThat(saved.getPrerequisites()).containsExactly("MATH-101", "MATH-220");
        assertThat(catalog.search("AI-401", "", false, JOHN)).singleElement()
                .satisfies(m -> assertThat(m.get("maxSeats")).isEqualTo(40));
    }

    // ------------------------------------------------------------------ edge cases

    @Test
    void fullCourseCannotBeRegistered() {
        assertThatThrownBy(() -> registration.processRegistration("10452", "DB-310", "10452"))
                .hasMessageStartingWith("Course full");
    }

    @Test
    void duplicateRegistrationIsRejected() {
        assertThatThrownBy(() -> registration.processRegistration("10452", "SE-210", "10452"))
                .hasMessageContaining("already enrolled");
    }

    @Test
    void cannotJoinWaitlistOfOpenCourseOrTwice() {
        assertThatThrownBy(() -> registration.joinWaitlist("10452", "CS-301", "10452")).hasMessageContaining("open seats");
        assertThatThrownBy(() -> registration.joinWaitlist("10452", "SE-202", "10452")).hasMessageContaining("already on the waitlist");
    }

    @Test
    void leavingWaitlistReindexesQueue() {
        registration.leaveWaitlist("20001", "SE-202", "20001");
        assertThat(waitlist.findByCourseCodeAndStudentId("SE-202", "10452").orElseThrow().getPosition()).isEqualTo(1);
    }

    @Test
    void ineligibleStudentIsSkippedDuringPromotion() {
        admin.placeHold("20001", "Financial", "Unpaid tuition", "admin");
        registration.processDrop("55412", "SE-202", "55412");

        assertThat(registration.isEnrolled("20001", "SE-202")).isFalse();
        assertThat(registration.isEnrolled("10452", "SE-202")).isTrue();
    }

    @Test
    void capacityIncreasePromotesFromWaitlist() {
        Course edit = copyOf(courses.findById("SE-202").orElseThrow());
        edit.setMaxSeats(32);
        admin.updateCourse("SE-202", edit, "admin");
        assertThat(registration.isEnrolled("20001", "SE-202")).isTrue();
        assertThat(registration.isEnrolled("10452", "SE-202")).isTrue();
        assertThat(waitlist.countByCourseCode("SE-202")).isZero();
    }

    @Test
    void capacityCannotDropBelowEnrollment() {
        Course edit = copyOf(courses.findById("SE-202").orElseThrow());
        edit.setMaxSeats(5);
        assertThatThrownBy(() -> admin.updateCourse("SE-202", edit, "admin")).hasMessageContaining("cannot be lower");
    }

    @Test
    void addDropClosedBlocksChanges() {
        LocalDate original = termSettings.getAddDropDeadline();
        termSettings.setAddDropDeadline(LocalDate.now().minusDays(1));
        try {
            assertThatThrownBy(() -> registration.processDrop("10452", "SE-210", "10452")).hasMessageContaining("add/drop period ended");
            assertThatThrownBy(() -> registration.processRegistration("10452", "CS-301", "10452")).hasMessageContaining("add/drop period ended");
        } finally {
            termSettings.setAddDropDeadline(original);
        }
    }

    @Test
    void archivedCourseLeavesCatalogButNotWithEnrolledStudents() {
        assertThatThrownBy(() -> admin.archiveCourse("SE-210", "admin")).hasMessageContaining("while students are enrolled");
        admin.archiveCourse("CS-401", "admin");
        assertThat(catalog.search("CS-401", "", false, JOHN)).isEmpty();
        assertThat(courses.findById("CS-401")).isPresent();
    }

    @Test
    void gradeEntryUpdatesTranscript() {
        Enrollment e = enrollments.findFirstByStudentIdAndCourseCodeAndStatus("10452", "SE-210", EnrollmentStatus.ENROLLED).orElseThrow();
        admin.enterGrade(e.getId(), "A", "admin");
        Transcript t = transcripts.buildTranscript("10452");
        assertThat(t.getTotalEarnedCredits()).isEqualTo(88);
        assertThat(t.getInProgressCredits()).isEqualTo(4);
        assertThatThrownBy(() -> admin.enterGrade(e.getId(), "Z", "admin")).hasMessageContaining("Invalid grade");
    }

    @Test
    void passedCourseCannotBeTakenAgain() {
        Enrollment e = enrollments.findFirstByStudentIdAndCourseCodeAndStatus("10452", "SE-210", EnrollmentStatus.ENROLLED).orElseThrow();
        admin.enterGrade(e.getId(), "B+", "admin");
        assertThatThrownBy(() -> registration.processRegistration("10452", "SE-210", "10452"))
                .hasMessageContaining("already passed SE-210");
    }

    @Test
    void courseScheduleIsValidatedAndNormalized() {
        Course edit = copyOf(courses.findById("AI-401").orElseThrow());
        edit.setDays("tue/thu");
        edit.setTime("9:00-10:20");
        admin.updateCourse("AI-401", edit, "admin");
        Course saved = courses.findById("AI-401").orElseThrow();
        assertThat(saved.getDays()).isEqualTo("Tue/Thu");
        assertThat(saved.getTime()).isEqualTo("09:00-10:20");

        Course dupDays = copyOf(saved);
        dupDays.setDays("Mon/Mon");
        assertThatThrownBy(() -> admin.updateCourse("AI-401", dupDays, "admin")).hasMessageContaining("listed twice");

        Course badTime = copyOf(saved);
        badTime.setTime("25:00-26:00");
        assertThatThrownBy(() -> admin.updateCourse("AI-401", badTime, "admin")).hasMessageContaining("Time must look like");

        Course backwards = copyOf(saved);
        backwards.setTime("11:00-10:00");
        assertThatThrownBy(() -> admin.updateCourse("AI-401", backwards, "admin")).hasMessageContaining("end after it starts");
    }

    @Test
    void courseCodeIsValidated() {
        Course c = copyOf(courses.findById("AI-401").orElseThrow());
        c.setCode("BAD' CODE");
        assertThatThrownBy(() -> admin.createCourse(c, "admin")).hasMessageContaining("Course code must look like");
        c.setCode("cs-501");
        assertThat(admin.createCourse(c, "admin").getCode()).isEqualTo("CS-501");
    }

    @Test
    void scheduleOverlapLogic() {
        Course a = course("Mon/Wed", "10:00-11:20");
        assertThat(a.conflictsWith(course("Mon/Wed", "10:30-11:50"))).isTrue();
        assertThat(a.conflictsWith(course("Wed", "11:00-12:00"))).isTrue();
        assertThat(a.conflictsWith(course("Mon/Wed", "11:20-12:40"))).isFalse(); // back-to-back is fine
        assertThat(a.conflictsWith(course("Tue/Thu", "10:00-11:20"))).isFalse();
        assertThat(course("Mon/Mon", "10:00-11:20").conflictsWith(a)).isTrue(); // legacy duplicate days must not crash
    }

    private static Course course(String days, String time) {
        Course c = new Course();
        c.setDays(days);
        c.setTime(time);
        return c;
    }

    private static Course copyOf(Course c) {
        Course x = new Course();
        x.setTitle(c.getTitle());
        x.setInstructor(c.getInstructor());
        x.setDepartment(c.getDepartment());
        x.setCredits(c.getCredits());
        x.setMaxSeats(c.getMaxSeats());
        x.setDays(c.getDays());
        x.setTime(c.getTime());
        x.setRoom(c.getRoom());
        x.setTerm(c.getTerm());
        x.setDescription(c.getDescription());
        x.setCategory(c.getCategory());
        x.setPrerequisites(c.getPrerequisites());
        return x;
    }
}
