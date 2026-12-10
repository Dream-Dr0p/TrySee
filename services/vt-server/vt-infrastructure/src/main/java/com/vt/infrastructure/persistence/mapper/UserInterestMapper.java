package com.vt.infrastructure.persistence.mapper;

import com.vt.infrastructure.persistence.po.InterestTagPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserInterestMapper {

    @Select("SELECT t.* FROM user_interest ui JOIN interest_tag t ON t.id = ui.tag_id "
            + "WHERE ui.user_id = #{userId} ORDER BY t.sort, t.id")
    List<InterestTagPO> findTagsByUserId(@Param("userId") long userId);

    @Delete("DELETE FROM user_interest WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") long userId);

    @Insert("<script>INSERT INTO user_interest (user_id, tag_id) VALUES "
            + "<foreach collection='tagIds' item='tagId' separator=','>(#{userId}, #{tagId})</foreach></script>")
    int insertBatch(@Param("userId") long userId, @Param("tagIds") List<Long> tagIds);

    @Select("SELECT COUNT(*) FROM user_interest WHERE user_id = #{userId}")
    int countByUserId(@Param("userId") long userId);
}
