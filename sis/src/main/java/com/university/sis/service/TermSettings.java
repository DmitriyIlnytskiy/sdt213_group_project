package com.university.sis.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.time.LocalDate;

/** Current term and add/drop deadline, configured in application.properties. */
@Component
public class TermSettings {
    private final String currentTerm;
    private LocalDate addDropDeadline;

    public TermSettings(@Value("${sis.term.current:Fall 2026}") String currentTerm,
                        @Value("${sis.term.add-drop-deadline:2026-12-15}") String addDropDeadline) {
        this.currentTerm = currentTerm;
        this.addDropDeadline = LocalDate.parse(addDropDeadline);
    }

    public String getCurrentTerm() { return currentTerm; }
    public LocalDate getAddDropDeadline() { return addDropDeadline; }

    /** Used by tests to simulate the add/drop period closing. */
    public void setAddDropDeadline(LocalDate addDropDeadline) { this.addDropDeadline = addDropDeadline; }

    public boolean isAddDropOpen() { return !LocalDate.now().isAfter(addDropDeadline); }
}
