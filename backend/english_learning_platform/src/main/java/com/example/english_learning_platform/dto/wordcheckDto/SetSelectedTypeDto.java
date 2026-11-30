package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

/**
 * POST /api/words/set-selected-type 请求体（接口文档 §3.3）：{ "typeId": number }
 * 语义：全局单选词库（一人一条），重复设置即覆盖（upsert user_selected_types，唯一键 user_id）。
 */
@Data
public class SetSelectedTypeDto {
    private Long typeId;
}
