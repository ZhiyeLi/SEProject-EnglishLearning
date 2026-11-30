package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/mark-passed 请求体（接口文档 §4.5）：{ "typeId": number, "wordId": number }
 * 打卡唯一持久化入口，业务规则：
 * 1. user_word_progress 按 (user_id, word_id) upsert：passed_at = 首次打卡时间，重复打卡同词不改（幂等）；
 * 2. 写 checkin_records learn 流水（study_date=今天），靠唯一键 (user_id,word_id,'learn',今天) 幂等。
 * 注意：今日新学词数由流水 COUNT(DISTINCT word_id) 得出，不维护独立计数列。
 */
@Data
public class MarkPassedDto {
    private Long typeId;
    private Long wordId;
}
