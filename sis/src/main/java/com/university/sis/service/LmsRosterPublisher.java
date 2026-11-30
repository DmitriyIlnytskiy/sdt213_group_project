package com.university.sis.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Integration point with the LMS Core module. The LMS team's API is not available yet,
 * so roster changes are logged and written to the audit trail instead of being sent.
 * Replace the body of publish() with the REST call once the LMS endpoint exists.
 */
@Component
public class LmsRosterPublisher {
    private static final Logger log = LoggerFactory.getLogger(LmsRosterPublisher.class);
    private final AuditService audit;

    public LmsRosterPublisher(AuditService audit) { this.audit = audit; }

    public void publish(String courseCode, String studentId, String change) {
        log.info("LMS roster sync: course={} student={} change={}", courseCode, studentId, change);
        audit.record("system", "LMS_ROSTER_SYNC", change + " " + studentId + " in " + courseCode);
    }
}
