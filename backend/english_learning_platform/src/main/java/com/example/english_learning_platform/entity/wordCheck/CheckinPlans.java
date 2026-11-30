package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 打卡计划实体，对应表 checkin_plans（接口文档 §6 子服务 D）。
 * 唯一键 uk_user_type(user_id, type_id)：每用户 × 每词库独立一份（替代旧 Java“全局唯一 active”语义）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckinPlans {
    /** 计划主键 */
    private Long planId;
    private Long userId;
    /** 词库 */
    private Long typeId;
    /** 每日目标词数，服务端必须校验 20~200（前端已预校验同界） */
    private Long wordsPerDay;
    /** 计划开始日；制订/修改即重置为当天 */
    private LocalDate startDate;
    /** active / paused / completed（常量见 constant.Default.STATUS_0/1/2）；当前前端仅消费 active */
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
