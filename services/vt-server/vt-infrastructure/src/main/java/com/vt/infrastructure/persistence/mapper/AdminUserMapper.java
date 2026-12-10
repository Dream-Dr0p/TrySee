package com.vt.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminUserMapper {

    @Select("SELECT id FROM admin_user WHERE username = #{username} AND status = 'ACTIVE' LIMIT 1")
    Long findIdByUsername(@Param("username") String username);

    @Select("SELECT public_id FROM admin_user WHERE username = #{username} AND status = 'ACTIVE' LIMIT 1")
    String findPublicIdByUsername(@Param("username") String username);
}
