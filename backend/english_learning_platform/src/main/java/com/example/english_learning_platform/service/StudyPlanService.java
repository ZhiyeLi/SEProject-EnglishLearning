package com.example.english_learning_platform.service;

import com.example.english_learning_platform.Vo.PlanStatisticsVo;
import com.example.english_learning_platform.Vo.StudyPlanVo;
import com.example.english_learning_platform.dto.studyPlanDto.StudyPlanDto;

import java.util.List;
import java.util.Map;

/**
 * 学习计划（/api/plans）服务。
 */
public interface StudyPlanService {

    /** 该用户全部计划（按日期、id 升序） */
    List<StudyPlanVo> getAllPlans(Long userId);

    /** 指定日期（yyyy-MM-dd）的计划 */
    List<StudyPlanVo> getPlansByDate(Long userId, String date);

    /** 今日计划 */
    List<StudyPlanVo> getTodayPlans(Long userId);

    /** 最早计划日期，返回 {"firstDate": "yyyy-MM-dd" 或 null} */
    Map<String, Object> getFirstPlanDate(Long userId);

    /** 计划统计 */
    PlanStatisticsVo getStatistics(Long userId);

    /** 创建计划，返回落库后的完整计划 */
    StudyPlanVo createPlan(Long userId, StudyPlanDto dto);

    /** 更新计划（仅非 null 字段生效） */
    StudyPlanVo updatePlan(Long userId, Long id, StudyPlanDto dto);

    /** 切换完成状态，返回最新计划 */
    StudyPlanVo toggleComplete(Long userId, Long id);

    /** 删除单条 */
    int deletePlan(Long userId, Long id);

    /** 批量删除，返回删除行数 */
    int batchDeletePlans(Long userId, List<Long> ids);
}
