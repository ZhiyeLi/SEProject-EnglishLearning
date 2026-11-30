package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 单词实体（拼写级一行），对应表 words（接口文档 §2、§4.1 Word Row Contract）。
 * 唯一键 uk_type_word_norm(type_id, word_normalized)：同拼写跨词库各一行、词库内拼写去重。
 * 唯一键 uk_word_type(word_id, type_id)：user_word_progress / checkin_records 复合外键的引用目标。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Words {
    /** 拼写级单词主键；前端 groupBySpelling 以 wordId 为去重/计数键，同一拼写的所有义项行共享同一 word_id */
    private Long wordId;
    /** 拼写原文（保留大小写/空格，展示用） */
    private String word;
    /** 归一化拼写 = LOWER(TRIM(word))，数据库生成列（STORED）只读——INSERT/UPDATE 勿写此列 */
    private String wordNormalized;
    /** 所属词库 */
    private Long typeId;
    /** 练习三（看图选词）配图；现全空，前端占位兜底 */
    private String imageUrl;
    /** 词库内展示排序（/unpassed 按 words.sort_order, sense.sort_order 排序） */
    private Long sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
