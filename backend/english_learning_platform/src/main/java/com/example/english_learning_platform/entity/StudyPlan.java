package com.example.english_learning_platform.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学习计划实体，对应表 plans（时间表模块，前端 /api/plans 契约）。
 * 与打卡模块的 wordCheck.CheckinPlans（checkin_plans 表）相互独立。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class StudyPlan {
    /** 计划主键 */
    private Long id;
    private Long userId;
    /** 计划所属日期（前端传 yyyy-MM-dd） */
    private LocalDate date;
    private String title;
    private String description;
    /** 分类，默认「其他」 */
    private String category;
    /** high / medium / low，默认 medium */
    private String priority;
    /** 开始时间，字符串形式（如 08:00），列 varchar */
    private String startTime;
    /** 结束时间，字符串形式（如 09:00），列 varchar */
    private String endTime;
    /** 是否完成（列 if_completed，查询时别名 completed） */
    private Boolean completed;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
