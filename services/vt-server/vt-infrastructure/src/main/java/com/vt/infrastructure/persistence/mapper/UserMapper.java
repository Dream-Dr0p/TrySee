package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.UserPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<UserPO> {

    @Select("SELECT token_version FROM `user` WHERE id = #{id} AND deleted_at IS NULL")
    Integer selectTokenVersion(@Param("id") long id);
}
