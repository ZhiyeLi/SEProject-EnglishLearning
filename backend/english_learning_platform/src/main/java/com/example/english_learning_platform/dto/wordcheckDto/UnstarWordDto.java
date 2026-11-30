package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/unstar 请求体（接口文档 §4.7）：{ "wordId": number }
 * 业务规则：starred = 0（无进度行时 no-op 返回 200）。
 */
@Data
public class UnstarWordDto {
    private Long wordId;
}
