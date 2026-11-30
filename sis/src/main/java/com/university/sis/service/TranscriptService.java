package com.university.sis.service;

import com.university.sis.model.*;
import com.university.sis.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.util.*;

/** Builds transcripts from graded enrollments and renders the official/unofficial documents (UC-06). */
@Service
@Transactional
public class TranscriptService {

    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final HoldRepository holds;
    private final DegreeAuditEngine degreeAudit;
    private final AuditService audit;

    public TranscriptService(StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments,
                             HoldRepository holds, DegreeAuditEngine degreeAudit, AuditService audit) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.holds = holds;
        this.degreeAudit = degreeAudit;
        this.audit = audit;
    }

    public Transcript buildTranscript(String studentId) {
        Student student = students.findById(studentId)
                .orElseThrow(() -> SisException.notFound("Student " + studentId + " not found."));
        Transcript t = new Transcript(student.getId(), student.getName(), student.getProgram());

        Map<String, List<Transcript.Line>> byTerm = new TreeMap<>(Comparator.comparingInt(TranscriptService::termOrder));
        int earned = 0;
        int inProgress = 0;
        for (Enrollment e : enrollments.findByStudentId(studentId)) {
            Course c = courses.findById(e.getCourseCode()).orElse(null);
            if (c == null) continue;
            if (e.getStatus() == EnrollmentStatus.COMPLETED && e.getGrade() != null) {
                byTerm.computeIfAbsent(e.getTerm(), k -> new ArrayList<>())
                        .add(new Transcript.Line(c.getCode(), c.getTitle(), c.getCredits(), e.getGrade()));
                if (e.isPassed()) earned += (int) Math.round(c.getCredits());
            } else if (e.getStatus() == EnrollmentStatus.ENROLLED) {
                inProgress += (int) Math.round(c.getCredits());
            }
        }
        byTerm.forEach((term, lines) -> t.getTerms().add(new Transcript.Term(term, lines, Transcript.calculateGpa(lines))));
        t.setCumulativeGpa(t.calculateGpa());
        t.setTotalEarnedCredits(earned);
        t.setInProgressCredits(inProgress);

        // Keep the stored profile totals in sync with the transcript.
        if (student.getGpa() != t.getCumulativeGpa() || student.getEarnedCredits() != earned) {
            student.setGpa(t.getCumulativeGpa());
            student.setEarnedCredits(earned);
        }
        return t;
    }

    /** Official copies are refused while the student has an active hold; unofficial copies are always available. */
    public String renderTranscriptHtml(String studentId, boolean official, String actor) {
        if (official && !holds.findByStudentIdAndActiveTrue(studentId).isEmpty()) {
            throw SisException.blocked("Official transcript release restricted by active hold.");
        }
        Transcript t = buildTranscript(studentId);
        DegreeAuditEngine.DegreeProgress progress = degreeAudit.evaluateProgress(studentId);
        audit.record(actor, official ? "TRANSCRIPT_OFFICIAL" : "TRANSCRIPT_UNOFFICIAL", "Transcript generated for " + studentId);

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><title>")
            .append(official ? "Official" : "Unofficial").append(" Transcript - ").append(esc(t.getStudentName()))
            .append("</title><style>body{font-family:Georgia,serif;max-width:800px;margin:30px auto;color:#1a202c}")
            .append("table{width:100%;border-collapse:collapse;margin:8px 0 18px}th,td{border:1px solid #cbd5e0;padding:6px 10px;text-align:left}")
            .append("th{background:#edf2f7}.wm{color:#c53030;font-weight:bold;letter-spacing:2px}")
            .append("@media print{.noprint{display:none}}</style></head><body>")
            .append("<button class=\"noprint\" onclick=\"window.print()\">Print / Save as PDF</button>")
            .append("<h1>University Student Information System</h1>")
            .append("<h2>").append(official ? "OFFICIAL ACADEMIC TRANSCRIPT" : "<span class=\"wm\">UNOFFICIAL</span> ACADEMIC TRANSCRIPT").append("</h2>")
            .append("<p><b>Student:</b> ").append(esc(t.getStudentName())).append(" &nbsp; <b>ID:</b> ").append(esc(t.getStudentId()))
            .append("<br><b>Program:</b> ").append(esc(t.getProgram()))
            .append("<br><b>Issued:</b> ").append(LocalDate.now()).append("</p>");

        for (Transcript.Term term : t.getTerms()) {
            html.append("<h3>").append(esc(term.term())).append("</h3><table><tr><th>Course</th><th>Title</th><th>Credits</th><th>Grade</th></tr>");
            for (Transcript.Line l : term.courses()) {
                html.append("<tr><td>").append(esc(l.courseCode())).append("</td><td>").append(esc(l.title()))
                    .append("</td><td>").append(l.credits()).append("</td><td>").append(esc(l.grade())).append("</td></tr>");
            }
            html.append("</table><p>Term GPA: ").append(String.format("%.2f", term.termGpa())).append("</p>");
        }
        html.append("<h3>Summary</h3><p>Cumulative GPA: <b>").append(String.format("%.2f", t.getCumulativeGpa()))
            .append("</b><br>Earned credits: <b>").append(t.getTotalEarnedCredits()).append("</b> of ").append(progress.totalRequired())
            .append("<br>Credits in progress: ").append(t.getInProgressCredits()).append("</p>");
        if (official) {
            html.append("<p><i>This document is an official record issued by the Office of the Registrar.</i></p>");
        }
        html.append("</body></html>");
        return html.toString();
    }

    /** Sort key for "Fall 2025" style term names: year, then Spring < Summer < Fall. */
    static int termOrder(String term) {
        if (term == null) return 0;
        String[] parts = term.trim().split("\\s+");
        int year = 0;
        try { year = Integer.parseInt(parts[parts.length - 1]); } catch (NumberFormatException ignored) {}
        String season = parts[0].toLowerCase();
        int s = season.startsWith("spring") ? 1 : season.startsWith("summer") ? 2 : season.startsWith("fall") ? 3 : 0;
        return year * 10 + s;
    }

    private static String esc(String s) { return s == null ? "" : HtmlUtils.htmlEscape(s); }
}
