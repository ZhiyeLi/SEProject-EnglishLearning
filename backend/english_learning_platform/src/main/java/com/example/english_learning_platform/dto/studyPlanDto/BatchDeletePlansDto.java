package com.example.english_learning_platform.dto.studyPlanDto;

import lombok.Data;

import java.util.List;

/**
 * 批量删除计划请求体（DELETE /api/plans/batch）。
 * 前端 planApi.batchDeletePlans 以 { data: { ids } } 形式发送。
 */
@Data
public class BatchDeletePlansDto {
    private List<Long> ids;
}
