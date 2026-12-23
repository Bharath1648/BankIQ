package com.bankiq.audit.service;

import java.util.Map;

import com.bankiq.audit.entity.AuditLog;
import com.bankiq.audit.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogs;

    public AuditService(AuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCustomerRegistration(Long userId, Long customerId) {
        auditLogs.save(new AuditLog(userId, "CUSTOMER_REGISTERED", "CUSTOMER", customerId,
                Map.of("outcome", "SUCCESS")));
    }
}
