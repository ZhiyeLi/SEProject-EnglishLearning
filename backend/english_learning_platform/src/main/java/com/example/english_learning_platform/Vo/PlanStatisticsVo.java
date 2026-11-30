package com.example.english_learning_platform.Vo;

import lombok.Data;

import java.util.Map;

/**
 * 计划统计响应对象（GET /api/plans/statistics）。
 * 形态与前端 planData.js getStatistics 本地兜底算法一致。
 */
@Data
public class PlanStatisticsVo {
    private long totalPlans;
    private long completedPlans;
    /** 完成率（百分数，保留 1 位小数），无计划时为 0.0 */
    private double completionRate;
    /** 按分类聚合：category -> {total, completed} */
    private Map<String, CategoryStatVo> categoryStats;

    @Data
    public static class CategoryStatVo {
        private long total;
        private long completed;
    }
}
