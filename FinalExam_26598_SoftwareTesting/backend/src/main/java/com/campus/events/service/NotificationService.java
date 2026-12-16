package com.campus.events.service;

import com.campus.events.config.AppProperties;
import com.campus.events.model.NotificationLog;
import com.campus.events.model.User;
import com.campus.events.repository.NotificationLogRepository;
import com.campus.events.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * REQ-23..25: sends confirmation, reminder, change, receipt, announcement and waitlist messages.
 * Delivery goes through deliver(); replace its body with the SendGrid/Twilio/FCM adapters (SRS 2.7, TBD-5).
 * A provider failure never breaks the business flow: the message is stored as FAILED and retried.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationLogRepository repo;
    private final UserRepository users;
    private final AppProperties props;

    public void notifyUser(User u, String type, String subject, String body, boolean alsoSms, boolean alsoPush) {
        if (u == null) return;
        if (u.getEmail() != null && !u.getEmail().isBlank()) send(u, type, "EMAIL", u.getEmail(), subject, body);
        if (alsoSms && u.getPhone() != null && !u.getPhone().isBlank()) send(u, type, "SMS", u.getPhone(), subject, body);
        if (alsoPush) send(u, type, "PUSH", u.getId(), subject, body);
    }

    public void notifyUser(User u, String type, String subject, String body) {
        notifyUser(u, type, subject, body, false, false);
    }

    public void notifyUserId(String userId, String type, String subject, String body) {
        users.findById(userId).ifPresent(u -> notifyUser(u, type, subject, body));
    }

    private void send(User u, String type, String channel, String recipient, String subject, String body) {
        NotificationLog n = new NotificationLog();
        n.setUserId(u.getId());
        n.setRecipient(recipient);
        n.setType(type);
        n.setChannel(channel);
        n.setSubject(subject);
        n.setBody(body);
        deliver(n);
        repo.save(n);
    }

    private void deliver(NotificationLog n) {
        n.setAttempts(n.getAttempts() + 1);
        if (props.isNotificationsFail()) {
            n.setStatus("FAILED");
            log.warn("Notification to {} failed (provider unavailable)", n.getRecipient());
            return;
        }
        n.setStatus("SENT");
        log.info("[{}] {} -> {} : {}", n.getChannel(), n.getType(), n.getRecipient(), n.getSubject());
    }

    /** Retries failed messages every minute, up to 5 attempts. */
    @Scheduled(fixedDelay = 60_000)
    public void retryFailed() {
        List<NotificationLog> failed = repo.findByStatusAndAttemptsLessThan("FAILED", 5);
        for (NotificationLog n : failed) {
            deliver(n);
            repo.save(n);
        }
    }

    public List<NotificationLog> forUser(String userId) { return repo.findByUserIdOrderByCreatedAtDesc(userId); }
}
