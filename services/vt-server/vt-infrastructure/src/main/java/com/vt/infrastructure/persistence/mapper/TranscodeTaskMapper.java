package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.TranscodeTaskPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface TranscodeTaskMapper extends BaseMapper<TranscodeTaskPO> {

    @Select("SELECT id FROM transcode_task WHERE status = 'PENDING' AND next_retry_at <= #{now} "
            + "ORDER BY next_retry_at, id LIMIT 1")
    Long findClaimableId(@Param("now") LocalDateTime now);

    @Update("UPDATE transcode_task SET status = 'RUNNING', owner = #{owner}, updated_at = CURRENT_TIMESTAMP(3) "
            + "WHERE id = #{id} AND status = 'PENDING'")
    int claim(@Param("id") long id, @Param("owner") String owner);

    @Update("UPDATE transcode_task SET status = 'PENDING', owner = NULL, next_retry_at = CURRENT_TIMESTAMP(3), "
            + "updated_at = CURRENT_TIMESTAMP(3) WHERE status = 'RUNNING' AND owner = #{owner}")
    int resetRunningOwnedBy(@Param("owner") String owner);
}
