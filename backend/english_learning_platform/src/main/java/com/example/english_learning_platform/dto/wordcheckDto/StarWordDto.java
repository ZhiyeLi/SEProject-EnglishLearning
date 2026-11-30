package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/star 请求体（接口文档 §4.7）：{ "wordId": number, "typeId": number? }
 * 业务规则：user_word_progress 行 upsert：starred=1、starred_at=now（无进度行时 no-op 返回 200）。
 * typeId 可选。
 */
@Data
public class StarWordDto {
    private Long wordId;
    private Long typeId;
}
