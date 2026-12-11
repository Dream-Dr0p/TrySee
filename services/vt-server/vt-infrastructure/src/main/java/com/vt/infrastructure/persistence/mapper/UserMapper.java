package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.UserPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<UserPO> {

    @Select("SELECT token_version FROM `user` WHERE id = #{id} AND deleted_at IS NULL")
    Integer selectTokenVersion(@Param("id") long id);

    @Select("SELECT id, public_id, nickname, created_at FROM `user` "
            + "WHERE public_id = #{publicId} AND deleted_at IS NULL")
    UserPO findByPublicId(@Param("publicId") String publicId);

    @Select("<script>SELECT id, public_id, nickname, created_at FROM `user` WHERE deleted_at IS NULL "
            + "AND id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<UserPO> findByIds(@Param("ids") List<Long> ids);

    @Select("SELECT created_at FROM `user` WHERE id = #{id} AND deleted_at IS NULL")
    LocalDateTime selectCreatedAt(@Param("id") long id);
}
