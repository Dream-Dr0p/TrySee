package com.vt.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AuditLogMapper {

    @Insert("INSERT INTO audit_log (operator_type, operator_id, action, target_type, target_public_id, "
            + "before_state, after_state) VALUES (#{operatorType}, #{operatorId}, #{action}, #{targetType}, "
            + "#{targetPublicId}, #{beforeState}, #{afterState})")
    int insert(@Param("operatorType") String operatorType,
               @Param("operatorId") long operatorId,
               @Param("action") String action,
               @Param("targetType") String targetType,
               @Param("targetPublicId") String targetPublicId,
               @Param("beforeState") String beforeState,
               @Param("afterState") String afterState);
}
