package com.vt.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vt.infrastructure.persistence.po.VideoReviewPO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VideoReviewMapper extends BaseMapper<VideoReviewPO> {
}
