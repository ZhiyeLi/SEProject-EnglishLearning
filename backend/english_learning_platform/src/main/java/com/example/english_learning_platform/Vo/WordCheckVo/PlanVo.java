package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 打卡计划响应对象：POST /api/words/plan 与 GET /api/words/plan/detail 的 data（接口文档 §6）。
 * 前端唯一强依赖 wordsPerDay；typeId/startDate/status 前端当前不消费但契约含之。
 */
@Data
public class PlanVo {
    /** 计划主键（可选返回，前端不消费） */
    private Long planId;
    private Long typeId;
    /** 每日目标词数（前端唯一强依赖的数值） */
    private Long wordsPerDay;
    /** YYYY-MM-DD（前端不消费） */
    private LocalDate startDate;
    /** 'active'（前端不消费） */
    private String status;
    // —— 以下为可选的计划进度快照（便于调试，前端不消费）——
    private Long totalWords;
    private Long passedCount;
    private Long remainingWords;
    private Long daysNeeded;
}
