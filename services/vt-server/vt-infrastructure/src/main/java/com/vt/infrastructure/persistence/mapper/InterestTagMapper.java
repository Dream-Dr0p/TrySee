package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.InterestTagPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InterestTagMapper extends BaseMapper<InterestTagPO> {

    @Select("SELECT COALESCE(MAX(sort), 0) FROM interest_tag")
    int maxSort();
}
