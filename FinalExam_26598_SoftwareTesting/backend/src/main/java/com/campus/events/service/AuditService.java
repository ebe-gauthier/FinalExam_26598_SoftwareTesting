package com.campus.events.service;

import com.campus.events.model.AuditLog;
import com.campus.events.model.User;
import com.campus.events.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository repo;

    public void log(User actor, String action, String detail, String ip, boolean success) {
        AuditLog a = new AuditLog();
        a.setUserId(actor == null ? null : actor.getId());
        a.setActor(actor == null ? "anonymous" : actor.getName());
        a.setAction(action);
        a.setDetail(detail);
        a.setIp(ip);
        a.setSuccess(success);
        repo.save(a);
    }

    public void log(User actor, String action, String detail) { log(actor, action, detail, null, true); }

    public List<AuditLog> recent() { return repo.findTop200ByOrderByAtDesc(); }
}
