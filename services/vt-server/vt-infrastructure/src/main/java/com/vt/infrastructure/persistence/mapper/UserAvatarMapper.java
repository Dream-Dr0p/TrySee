package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.AvatarVersionRow;
import com.vt.infrastructure.persistence.po.UserAvatarRow;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserAvatarMapper {

    @Insert("INSERT INTO user_avatar (user_id, image_jpeg, sha256) "
            + "VALUES (#{userId}, #{jpeg}, #{sha256}) "
            + "ON DUPLICATE KEY UPDATE image_jpeg = VALUES(image_jpeg), sha256 = VALUES(sha256)")
    int upsert(@Param("userId") long userId, @Param("jpeg") byte[] jpeg, @Param("sha256") String sha256);

    @Select("SELECT sha256 FROM user_avatar WHERE user_id = #{userId}")
    String findSha256(@Param("userId") long userId);

    @Select("<script>SELECT user_id, sha256 FROM user_avatar WHERE user_id IN "
            + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<AvatarVersionRow> findSha256ByUserIds(@Param("userIds") List<Long> userIds);

    @Select("SELECT a.image_jpeg, a.sha256 FROM user_avatar a "
            + "JOIN `user` u ON u.id = a.user_id "
            + "WHERE u.public_id = #{publicId} AND u.deleted_at IS NULL")
    @Results({
            @Result(column = "image_jpeg", property = "imageJpeg"),
            @Result(column = "sha256", property = "sha256")
    })
    UserAvatarRow findByUserPublicId(@Param("publicId") String publicId);
}
