package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.InterestTagPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface VideoTagMapper {

    @Delete("DELETE FROM video_tag WHERE video_id = #{videoId}")
    int deleteByVideoId(@Param("videoId") long videoId);

    @Insert("INSERT INTO video_tag (video_id, tag_id) VALUES (#{videoId}, #{tagId})")
    int insert(@Param("videoId") long videoId, @Param("tagId") long tagId);

    @Select("SELECT t.* FROM interest_tag t JOIN video_tag vt ON vt.tag_id = t.id "
            + "WHERE vt.video_id = #{videoId} ORDER BY t.sort, t.id")
    List<InterestTagPO> findTags(@Param("videoId") long videoId);
}
