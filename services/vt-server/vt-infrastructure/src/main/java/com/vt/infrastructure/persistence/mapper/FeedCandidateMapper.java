package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.FeedCandidateRow;
import com.vt.infrastructure.persistence.po.VideoTagRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 四路召回 SQL。可见性、自己、不感兴趣在 SQL 层排除；
 * 曝光去重与作者频控依赖「已返回集合」，只能在排序阶段做。
 */
@Mapper
public interface FeedCandidateMapper {

    String BASE_COLUMNS = "SELECT v.id AS video_id, v.public_id AS video_public_id, v.user_id AS author_id, "
            + "u.public_id AS author_public_id, u.nickname AS author_nickname, a.sha256 AS author_avatar_sha256, "
            + "v.play_key, v.cover_key, v.duration_ms, v.published_at, u.created_at AS author_created_at, "
            + "(SELECT COUNT(*) FROM video_like l WHERE l.video_id = v.id) AS like_count, "
            + "(SELECT COUNT(*) FROM video_comment c WHERE c.video_id = v.id AND c.status = 'NORMAL') AS comment_count "
            + "FROM video v "
            + "JOIN `user` u ON u.id = v.user_id AND u.deleted_at IS NULL "
            + "LEFT JOIN user_avatar a ON a.user_id = u.id "
            + "WHERE v.status = 'PUBLISHED' AND v.visibility = 'PUBLIC' AND v.deleted_at IS NULL "
            + "AND v.play_key IS NOT NULL AND v.user_id != #{viewerId} "
            + "AND NOT EXISTS (SELECT 1 FROM user_behavior_event b WHERE b.user_id = #{viewerId} "
            + "AND b.video_id = v.id AND b.action = 'NOT_INTERESTED') ";

    /** R1 兴趣共现：命中用户兴趣标签，按发布时间倒序。 */
    @Select("<script>" + BASE_COLUMNS
            + "AND EXISTS (SELECT 1 FROM video_tag vt JOIN interest_tag t ON t.id = vt.tag_id "
            + "WHERE vt.video_id = v.id AND t.code IN "
            + "<foreach collection='codes' item='code' open='(' separator=',' close=')'>#{code}</foreach>) "
            + "ORDER BY v.published_at DESC, v.id DESC LIMIT #{limit}</script>")
    List<FeedCandidateRow> recallByInterest(@Param("viewerId") long viewerId,
                                            @Param("codes") List<String> codes,
                                            @Param("limit") int limit);

    /** R2 新用户扶持：作者注册未满 7 天。 */
    @Select(BASE_COLUMNS
            + "AND u.created_at >= DATE_SUB(NOW(3), INTERVAL 7 DAY) "
            + "ORDER BY v.published_at DESC, v.id DESC LIMIT #{limit}")
    List<FeedCandidateRow> recallByNewCreator(@Param("viewerId") long viewerId, @Param("limit") int limit);

    /** R3 作者近 7 日热度：近 7 日点赞 + 评论数排序。 */
    @Select(BASE_COLUMNS
            + "ORDER BY ((SELECT COUNT(*) FROM video_like l7 WHERE l7.video_id = v.id "
            + "AND l7.created_at >= DATE_SUB(NOW(3), INTERVAL 7 DAY)) "
            + "+ (SELECT COUNT(*) FROM video_comment c7 WHERE c7.video_id = v.id AND c7.status = 'NORMAL' "
            + "AND c7.created_at >= DATE_SUB(NOW(3), INTERVAL 7 DAY))) DESC, "
            + "v.published_at DESC, v.id DESC LIMIT #{limit}")
    List<FeedCandidateRow> recallByAuthorHeat(@Param("viewerId") long viewerId, @Param("limit") int limit);

    /** R4 探索：最近 30 天随机抽样，保证新作者有曝光。 */
    @Select(BASE_COLUMNS + "AND v.published_at >= DATE_SUB(NOW(3), INTERVAL 30 DAY) ORDER BY RAND() LIMIT #{limit}")
    List<FeedCandidateRow> recallExplore(@Param("viewerId") long viewerId, @Param("limit") int limit);

    @Select("<script>SELECT vt.video_id, t.public_id, t.code, t.name_zh, t.name_en, t.enabled "
            + "FROM video_tag vt JOIN interest_tag t ON t.id = vt.tag_id WHERE vt.video_id IN "
            + "<foreach collection='videoIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "ORDER BY t.sort, t.id</script>")
    List<VideoTagRow> findTags(@Param("videoIds") List<Long> videoIds);
}
