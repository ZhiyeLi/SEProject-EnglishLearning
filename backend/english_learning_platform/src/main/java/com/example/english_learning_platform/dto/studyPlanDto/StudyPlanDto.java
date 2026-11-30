package com.example.english_learning_platform.dto.studyPlanDto;

import lombok.Data;

/**
 * 学习计划请求体（POST /api/plans 创建、PUT /api/plans/{id} 更新共用）。
 * 创建时 date 必填；更新时各字段可选（null 表示不修改，date 仅在显式传入时修改）。
 */
@Data
public class StudyPlanDto {
    /** yyyy-MM-dd 字符串，创建时必填 */
    private String date;
    private String title;
    private String description;
    private String category;
    private String priority;
    private String startTime;
    private String endTime;
    private Boolean completed;
}
