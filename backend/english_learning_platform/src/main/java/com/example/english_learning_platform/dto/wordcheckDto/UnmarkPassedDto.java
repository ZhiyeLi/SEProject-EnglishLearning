package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/unmark-passed 请求体（接口文档 §4.6）：{ "typeId": number, "wordId": number }
 * 业务规则：passed_at = NULL（进度行保留，review_count 等不清零）；
 * 撤销当天该词的 learn 流水（物理 DELETE 或置 revoked_at，按 schema 契约）；
 * 无进度行/无流水时为 no-op 也返回 200。
 */
@Data
public class UnmarkPassedDto {
    private Long typeId;
    private Long wordId;
}
