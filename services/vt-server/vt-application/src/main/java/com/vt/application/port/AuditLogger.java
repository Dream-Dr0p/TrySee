package com.vt.application.port;

/**
 * 管理端审计日志端口。
 */
public interface AuditLogger {

    void log(String operatorType, long operatorId, String action, String targetType,
             String targetPublicId, String beforeState, String afterState);
}
