package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 词汇类型（词库）实体，对应表 word_types（接口文档 §2、§3.1 子服务 A）。
 * type_id 1~4 为前端硬编码契约（1 基础词汇 / 2 四级词汇 / 3 六级词汇 / 4 托福雅思词汇），顺序不可变更。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WordsTypes {
    /** 词库主键（前端唯一规范字段 typeId；顺序 1~4 固定） */
    private Long typeId;
    /** 词库中文名 */
    private String name;
    /** 词库描述 */
    private String description;
    /** 该词库拼写级单词数（= words 表该 type_id 行数），导入时刷新，勿实时重算 */
    private Long totalWords;
    /** 前端词库卡片主题色（emerald/blue/purple/orange）；NULL 时前端用中性默认 */
    private String color;
    /** 前端词库卡片图标（FontAwesome class 如 fa-leaf）；NULL 时前端用中性默认 */
    private String icon;
}
