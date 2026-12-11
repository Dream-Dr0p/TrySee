package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.VideoPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface VideoMapper extends BaseMapper<VideoPO> {

    /** 出页前可见性兜底复查：审核期内状态变化不能漏出快照。 */
    @Select("<script>SELECT public_id FROM video WHERE status = 'PUBLISHED' AND visibility = 'PUBLIC' "
            + "AND deleted_at IS NULL AND public_id IN "
            + "<foreach collection='publicIds' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<String> selectPublishedPublicIds(@Param("publicIds") List<String> publicIds);
}
