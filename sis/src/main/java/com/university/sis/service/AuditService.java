package com.university.sis.service;

import com.university.sis.model.AuditLog;
import com.university.sis.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import java.util.List;

/** Writes the audit trail required by the reliability/auditability requirement. Entries are never updated or deleted. */
@Service
public class AuditService {
    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    public void record(String actor, String action, String details) {
        repo.save(new AuditLog(actor, action, details));
    }

    public List<AuditLog> recent() { return repo.findTop200ByOrderByIdDesc(); }
}
