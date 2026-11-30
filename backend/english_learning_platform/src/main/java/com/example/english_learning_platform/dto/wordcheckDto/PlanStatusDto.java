package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * PUT /api/words/plan/status 请求体（接口文档 §6.3）：{ "planId": number, "status": 'active'|'paused'|'completed' }
 * 注意：前端无消费者、封装已删除——后端可不实现，或保留给未来暂停/完成计划 UI（实现时校验枚举值）。
 */
@Data
public class PlanStatusDto {
    private Long planId;
    /** 枚举：active / paused / completed */
    private String status;
}
