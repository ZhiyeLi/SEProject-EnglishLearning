package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户已选词库实体，对应表 user_selected_types（接口文档 §3.2/§3.3 子服务 A）。
 * 唯一键 uk_user(user_id)：一人一条（全局单选），upsert 维护（存在则 UPDATE 覆盖、否则 INSERT）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserSelectedTypes {
    private Long id;
    private Long userId;
    /** 选中的词库 */
    private Long typeId;
    /** 选择时间（覆盖时刷新） */
    private LocalDateTime selectedDate;
}
