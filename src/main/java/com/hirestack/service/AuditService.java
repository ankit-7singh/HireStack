package com.hirestack.service;

import com.hirestack.entity.AuditLog;
import com.hirestack.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class AuditService {
    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository r) {
        repo = r;
    }

    public void log(Long actor, String action, String type, Long id, String desc, HttpServletRequest req) {
        AuditLog a = new AuditLog();
        a.setActorId(actor);
        a.setAction(action);
        a.setEntityType(type);
        a.setEntityId(id);
        a.setDescription(desc);
        a.setIpAddress(req == null ? null : req.getRemoteAddr());
        repo.save(a);
    }

    public void log(Long actor, String action, String type, Long id, String desc) {
        log(actor, action, type, id, desc, null);
    }
}
