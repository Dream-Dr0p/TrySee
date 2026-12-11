package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.IdCountRow;
import com.vt.infrastructure.persistence.po.VideoCommentPO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface VideoCommentMapper {

    @Insert("INSERT INTO video_comment (public_id, video_id, user_id, parent_id, content, status) "
            + "VALUES (#{publicId}, #{videoId}, #{userId}, #{parentId}, #{content}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(VideoCommentPO po);

    @Select("SELECT * FROM video_comment WHERE public_id = #{publicId} AND status = 'NORMAL'")
    VideoCommentPO findByPublicId(@Param("publicId") String publicId);

    @Select("<script>SELECT * FROM video_comment WHERE video_id = #{videoId} AND parent_id IS NULL "
            + "AND status = 'NORMAL' "
            + "<if test='afterCreatedAt != null'> AND (created_at &lt; #{afterCreatedAt} "
            + "OR (created_at = #{afterCreatedAt} AND id &lt; #{afterId})) </if>"
            + "ORDER BY created_at DESC, id DESC LIMIT #{size}</script>")
    List<VideoCommentPO> findTopLevelPage(@Param("videoId") long videoId,
                                          @Param("afterCreatedAt") LocalDateTime afterCreatedAt,
                                          @Param("afterId") Long afterId,
                                          @Param("size") int size);

    @Select("SELECT * FROM video_comment WHERE parent_id = #{parentId} AND status = 'NORMAL' "
            + "ORDER BY created_at ASC, id ASC LIMIT #{size}")
    List<VideoCommentPO> findReplies(@Param("parentId") long parentId, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM video_comment WHERE parent_id = #{parentId} AND status = 'NORMAL'")
    int countReplies(@Param("parentId") long parentId);

    @Select("SELECT COUNT(*) FROM video_comment WHERE video_id = #{videoId} AND status = 'NORMAL'")
    long countByVideo(@Param("videoId") long videoId);

    @Select("<script>SELECT video_id, COUNT(*) AS total FROM video_comment WHERE status = 'NORMAL' "
            + "AND video_id IN <foreach collection='videoIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY video_id</script>")
    List<IdCountRow> countByVideoIds(@Param("videoIds") List<Long> videoIds);

    @Update("UPDATE video_comment SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") long id, @Param("status") String status);

    @Update("UPDATE video_comment SET status = 'DELETED' WHERE parent_id = #{parentId} AND status = 'NORMAL'")
    int deleteReplies(@Param("parentId") long parentId);
}
