package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户单词进度实体（当前状态表），对应表 user_word_progress（接口文档 §2、子服务 B/C/E）。
 * 唯一键 uk_user_word(user_id, word_id)：一个单词在全库只有一条进度行。
 * 打卡判据 = passed_at IS NOT NULL（单字段判据，NULL=未打卡，替代旧 passed/passed_date 双判据）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserWordProgress {
    /** 进度行主键 */
    private Long progressId;
    private Long userId;
    /** 单词（拼写级） */
    private Long wordId;
    /** 冗余词库ID：按词库统计走索引 idx_progress_user_type；与 word_id 一致由复合外键 (word_id, type_id) 保证 */
    private Long typeId;
    /** 首次打卡时间；NULL=未打卡。重复打卡同词不改此值（幂等）；unmark-passed 置 NULL（review_count 等不清零） */
    private LocalDateTime passedAt;
    /** 复习次数权威计数（每次 /review +1、/review/undo -1 下限 0）。复习轮次 = 该类型全部已打卡词的最小值 + 1（前端派生） */
    private Long reviewCount;
    /** 最近复习时间；好友周排行的统计口径（周窗口内落此字段的 DISTINCT word_id，不是 passed_at） */
    private LocalDateTime lastReviewedAt;
    /** 练习次数权威计数（/practice +1）；/progress 的 totalPractice = SUM(practice_count) */
    private Long practiceCount;
    /** 最近练习时间 */
    private LocalDateTime lastPracticedAt;
    /** 收藏标记 0/1（替代旧 localStorage wordStarred，经 /star /unstar 读写） */
    private Integer starred;
    /** 收藏时间 */
    private LocalDateTime starredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
