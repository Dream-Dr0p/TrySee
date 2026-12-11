package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.AuthorCountRow;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RecommendationExposureMapper {

    /** 唯一键（viewer, video, exposed_day）天然去重，跨天允许重复曝光。 */
    @Insert("INSERT IGNORE INTO recommendation_exposure (viewer_id, video_id, author_id, session_id) "
            + "VALUES (#{viewerId}, #{videoId}, #{authorId}, #{sessionId})")
    int insertIgnore(@Param("viewerId") long viewerId, @Param("videoId") long videoId,
                     @Param("authorId") long authorId, @Param("sessionId") String sessionId);

    @Select("SELECT DISTINCT video_id FROM recommendation_exposure "
            + "WHERE viewer_id = #{viewerId} AND exposed_at >= #{since}")
    List<Long> exposedVideoIds(@Param("viewerId") long viewerId, @Param("since") LocalDateTime since);

    @Select("SELECT author_id, COUNT(*) AS total FROM recommendation_exposure "
            + "WHERE viewer_id = #{viewerId} AND exposed_at >= #{since} GROUP BY author_id")
    List<AuthorCountRow> authorCounts(@Param("viewerId") long viewerId, @Param("since") LocalDateTime since);
}
