package com.vt.infrastructure.persistence;

import com.vt.application.port.AuditLogger;
import com.vt.infrastructure.persistence.mapper.AuditLogMapper;
import org.springframework.stereotype.Component;

@Component
public class AuditLoggerImpl implements AuditLogger {

    private final AuditLogMapper mapper;

    public AuditLoggerImpl(AuditLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void log(String operatorType, long operatorId, String action, String targetType,
                    String targetPublicId, String beforeState, String afterState) {
        mapper.insert(operatorType, operatorId, action, targetType, targetPublicId, beforeState, afterState);
    }
}
