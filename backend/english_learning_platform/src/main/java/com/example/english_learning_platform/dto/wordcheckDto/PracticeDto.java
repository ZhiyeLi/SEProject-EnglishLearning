package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/practice 请求体（接口文档 §5.3）：{ "wordId": number, "typeId": number, "idempotencyKey": string? }
 * 业务规则：
 * 1. user_word_progress 行 upsert：practice_count = practice_count + 1、last_practiced_at = now；
 * 2. 写 practice 流水（幂等同 mark-passed：唯一键 (user_id,word_id,'practice',今天)）；
 * 3. idempotencyKey：客户端幂等键（前端 2026-11-26 起每动作生成 UUID 携带）；
 *    字段仍为可选，后端不得假设必传（缺省不带键则不做防重）。
 * 消费方口径：练习轮次 = 该类型全部已打卡词 practice_count 的最小值 + 1（前端派生）；
 * “每练习 100 词休息提醒”累计数由 /progress 的 totalPractice 提供。
 */
@Data
public class PracticeDto {
    private Long wordId;
    private Long typeId;
    /** 可选：客户端幂等键（当前前端不传） */
    private String idempotencyKey;
}
