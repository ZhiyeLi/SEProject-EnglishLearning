package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/review/undo 请求体（接口文档 §5.2）：{ "wordId": number }
 * 业务规则：review_count = GREATEST(review_count - 1, 0)（下限 0）；
 * 不撤销流水（review 流水按日唯一，仅作当日行为记录）。
 */
@Data
public class UndoReviewDto {
    private Long wordId;
}
