package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.IdCountRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface VideoLikeMapper {

    /** 唯一键兜底幂等，不做先查后插。 */
    @Insert("INSERT IGNORE INTO video_like (user_id, video_id) VALUES (#{userId}, #{videoId})")
    int insertIgnore(@Param("userId") long userId, @Param("videoId") long videoId);

    @Delete("DELETE FROM video_like WHERE user_id = #{userId} AND video_id = #{videoId}")
    int delete(@Param("userId") long userId, @Param("videoId") long videoId);

    @Select("SELECT COUNT(*) FROM video_like WHERE user_id = #{userId} AND video_id = #{videoId}")
    int exists(@Param("userId") long userId, @Param("videoId") long videoId);

    @Select("SELECT COUNT(*) FROM video_like WHERE video_id = #{videoId}")
    long countByVideo(@Param("videoId") long videoId);

    @Select("<script>SELECT video_id, COUNT(*) AS total FROM video_like WHERE video_id IN "
            + "<foreach collection='videoIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY video_id</script>")
    List<IdCountRow> countByVideoIds(@Param("videoIds") List<Long> videoIds);

    @Select("<script>SELECT video_id FROM video_like WHERE user_id = #{userId} AND video_id IN "
            + "<foreach collection='videoIds' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Long> likedVideoIds(@Param("userId") long userId, @Param("videoIds") List<Long> videoIds);
}
