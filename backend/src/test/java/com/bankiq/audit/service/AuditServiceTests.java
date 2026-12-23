package com.bankiq.audit.service;

import java.util.Map;

import com.bankiq.audit.entity.AuditLog;
import com.bankiq.audit.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditServiceTests {

    @Test
    void registrationEventContainsOnlyIdentifiersAndSafeMetadata() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        new AuditService(repository).recordCustomerRegistration(101L, 202L);

        var captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        var event = captor.getValue();
        assertEquals(101L, event.getUserId());
        assertEquals("CUSTOMER_REGISTERED", event.getAction());
        assertEquals("CUSTOMER", event.getEntityType());
        assertEquals(202L, event.getEntityId());
        assertEquals(Map.of("outcome", "SUCCESS"), event.getDetails());
    }
}
