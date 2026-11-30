package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 词库类型行：GET /api/words/types 响应数组元素（接口文档 §3.1）。
 * 前端只认 typeId（不认 id）；color/icon 缺失时前端用中性默认。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WordsTypeVo {
    /** 词库主键（1~4，前端唯一规范字段） */
    private Long typeId;
    private String name;
    private String description;
    /** 该词库单词数（拼写级，= word_types.total_words，勿实时重算） */
    private Long totalWords;
    /** 可选：词库卡片主题色（缺失时前端用中性默认） */
    private String color;
    /** 可选：词库卡片图标 FontAwesome class（缺失时前端用中性默认） */
    private String icon;
}
