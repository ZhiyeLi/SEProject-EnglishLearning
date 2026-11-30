package com.example.english_learning_platform.mapper;

import com.example.english_learning_platform.Vo.StudyPlanVo;
import com.example.english_learning_platform.entity.StudyPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 学习计划（plans 表）Mapper，SQL 见 resources/mapper/StudyPlanMapper.xml。
 * 所有查询/写入均以 user_id 限定行归属。
 */
@Mapper
public interface StudyPlanMapper {

    /** 该用户全部计划，按日期、id 升序 */
    List<StudyPlanVo> findAllByUser(@Param("userId") Long userId);

    /** 该用户指定日期的计划 */
    List<StudyPlanVo> findByUserAndDate(@Param("userId") Long userId, @Param("date") LocalDate date);

    /** 按 id + user_id 查单条（跨用户不可见） */
    StudyPlanVo findByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    /** 插入，主键回填到 entity.id */
    int insert(StudyPlan plan);

    /** 动态更新（仅非 null 字段），限本用户行 */
    int update(StudyPlan plan);

    /** 原子切换完成状态（1 - if_completed），限本用户行，返回受影响行数 */
    int toggleCompleteByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    /** 删除单条，限本用户行 */
    int deleteByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    /** 批量删除，限本用户行 */
    int deleteBatch(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /** 该用户最早的计划日期，无计划时返回 null */
    LocalDate findFirstDate(@Param("userId") Long userId);
}
