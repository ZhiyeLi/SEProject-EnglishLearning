package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/review 请求体（接口文档 §5.1）：{ "wordId": number, "typeId": number, "idempotencyKey": string? }
 * 业务规则：
 * 1. user_word_progress 行 upsert：review_count = review_count + 1、last_reviewed_at = now；
 * 2. 写 review 流水（唯一键 (user_id,word_id,'review',今天) 幂等——同词同日重复复习不重复计流水；
 *    review_count 每次点击都 +1，两者口径不同勿混淆）；
 * 3. idempotencyKey：客户端幂等键（契约：每动作一个键，uk_user_idempotency 防重）。
 *    前端 2026-11-26 起接入：wordData.js 每次上报动作生成 UUID 随请求携带；
 *    字段仍为可选（后端不得假设必传）——缺省不带键则不做防重（NULL 不受唯一键约束）。
 */
@Data
public class ReviewDto {
    private Long wordId;
    private Long typeId;
    /** 可选：客户端幂等键（当前前端不传） */
    private String idempotencyKey;
}
