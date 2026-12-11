package com.vt.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BehaviorEventMapper {

    @Insert("INSERT INTO user_behavior_event (user_id, video_id, action, reason_code) "
            + "VALUES (#{userId}, #{videoId}, #{action}, #{reasonCode})")
    int insert(@Param("userId") long userId, @Param("videoId") long videoId,
               @Param("action") String action, @Param("reasonCode") String reasonCode);

    @Select("SELECT COUNT(*) FROM user_behavior_event WHERE user_id = #{userId}")
    int countByUser(@Param("userId") long userId);

    @Select("SELECT DISTINCT video_id FROM user_behavior_event WHERE user_id = #{userId} "
            + "AND action = 'NOT_INTERESTED'")
    List<Long> notInterestedVideoIds(@Param("userId") long userId);

    @Select("SELECT DISTINCT video_id FROM user_behavior_event WHERE user_id = #{userId} "
            + "AND action = #{action} ORDER BY video_id DESC LIMIT #{limit}")
    List<Long> findVideosByAction(@Param("userId") long userId, @Param("action") String action,
                                  @Param("limit") int limit);
}
