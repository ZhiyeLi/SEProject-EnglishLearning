package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 打卡流水实体（逐次学习行为日志），对应表 checkin_records（接口文档 §2、M1 契约定论）。
 * 唯一键 uk_user_word_event_date(user_id, word_id, event_type, study_date)：
 * 同词同行为同日只计一条流水（防重复计数）；写入用 INSERT IGNORE / ON DUPLICATE KEY UPDATE 幂等。
 * 权威计数口径：复习次数 = user_word_progress.review_count（每次动作 +1）；今日词数 = 当日有效流水 COUNT(DISTINCT word_id)。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckinRecords {
    /** 流水主键 */
    private Long recordId;
    private Long userId;
    /** 单词（拼写级） */
    private Long wordId;
    /** 冗余词库ID；与 word_id 一致由复合外键 (word_id, type_id) → words 保证 */
    private Long typeId;
    /** 学习行为类型：learn=新学打卡 / review=复习 / practice=练习 */
    private String eventType;
    /** 行为所属日期（统计按此分组，非按 checkin_time 截断） */
    private LocalDate studyDate;
    /** 客户端幂等键（契约：每动作一个键）；NULL 不参与唯一键 uk_user_idempotency（缺省不带键不做防重） */
    private String idempotencyKey;
    /** 打卡时刻；/today-words 按此列升序返回（= 记忆本今日顺序） */
    private LocalDateTime checkinTime;
    /** 撤销时间；NULL=有效流水。撤销契约：置此时间戳（或物理 DELETE），勿插入同槽位新行 */
    private LocalDateTime revokedAt;
}
