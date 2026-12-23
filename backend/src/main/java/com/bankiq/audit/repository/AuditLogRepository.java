package com.bankiq.audit.repository;

import com.bankiq.audit.entity.AuditLog;
import org.springframework.data.repository.Repository;

public interface AuditLogRepository extends Repository<AuditLog, Long> {

    <S extends AuditLog> S save(S event);
}
