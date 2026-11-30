package com.example.english_learning_platform.mapper;

import com.example.english_learning_platform.Vo.WordCheckVo.PlanVo;
import com.example.english_learning_platform.entity.wordCheck.CheckinPlans;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PlanMapper {


    void addPlan(CheckinPlans checkinPlans);

    @Select("Select * from checkin_plans where user_id=#{userId} and type_id=#{typeId}")
    PlanVo getPlanInfo(Long userId, Long typeId);

    /** typeId 是否存在于 word_types（§6.1 服务端校验用）。 */
    @Select("SELECT COUNT(*) FROM word_types WHERE type_id = #{typeId}")
    Long countType(Long typeId);
}
