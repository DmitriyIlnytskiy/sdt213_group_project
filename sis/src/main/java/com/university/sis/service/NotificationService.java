package com.university.sis.service;

import com.university.sis.model.Notification;
import com.university.sis.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/** In-app notifications shown on the student dashboard. */
@Service
@Transactional
public class NotificationService {
    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) { this.repo = repo; }

    public void notify(String studentId, String message) {
        repo.save(new Notification(studentId, message));
    }

    public List<Notification> forStudent(String studentId) {
        return repo.findByStudentIdOrderByCreatedAtDesc(studentId);
    }

    public void markRead(String studentId, Long id) {
        repo.findById(id)
                .filter(n -> n.getStudentId().equals(studentId))
                .ifPresent(Notification::markRead);
    }
}
