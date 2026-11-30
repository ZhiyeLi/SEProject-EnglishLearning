package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 词库打卡进度值（接口文档 §7.1）：GET /api/words/progress 响应中以 typeId 字符串为键的 value，形如
 * { "1": { "passedCount": 3 }, "2": { "passedCount": 5 }, ... }
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TypeProgressVo {
    private String type;
    /** 该词库 passed_at 非 NULL 的拼写级去重词数（COUNT(DISTINCT word_id)） */
    private Long passedCount;
}
