package com.example.english_learning_platform.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * user_word_progress 当前状态表读写（接口文档 §2、子服务 B/C）。
 * 唯一键 uk_user_word(user_id, word_id)：一个单词在全库只有一条进度行。
 * 打卡判据 = passed_at IS NOT NULL（单字段）；review_count/practice_count/starred 各自权威计数。
 * 全部写操作用 INSERT ... ON DUPLICATE KEY UPDATE 实现 upsert 语义（幂等）。
 */
@Mapper
public interface UserWordProgressMapper {

    /**
     * 打卡 upsert（§4.5）：新行 passed_at=NOW()；已有行 COALESCE 保持首次打卡时间不变，
     * unmark 置 NULL 后重新打卡则恢复为 NOW()。重复打卡幂等。
     * last_reviewed_at/last_practiced_at/starred_at 初始 NULL（语义=最近复习/练习/收藏时间，
     * 只应由 /review、/practice、/star 写入，否则污染好友周排行口径 §10）。
     */
    @Insert("INSERT INTO user_word_progress " +
            "(user_id, word_id, type_id, passed_at, review_count, last_reviewed_at, " +
            " practice_count, last_practiced_at, starred, starred_at, created_at, updated_at) " +
            "VALUES (#{userId}, #{wordId}, #{typeId}, NOW(), 0, NULL, 0, NULL, 0, NULL, NOW(), NOW()) " +
            "ON DUPLICATE KEY UPDATE passed_at = COALESCE(passed_at, NOW()), updated_at = NOW()")
    void upsertPassed(@Param("userId") Long userId, @Param("wordId") Long wordId, @Param("typeId") Long typeId);

    /** 取消打卡（§4.6）：passed_at 置 NULL，进度行保留（review_count 等不清零）。 */
    @Update("UPDATE user_word_progress SET passed_at = NULL " +
            "WHERE user_id = #{userId} AND type_id = #{typeId} AND word_id = #{wordId}")
    void unmarkPassed(@Param("userId") Long userId, @Param("typeId") Long typeId, @Param("wordId") Long wordId);

    /** 收藏 upsert（§4.7）：无进度行先建行，有则置 starred=1、starred_at=NOW()。 */
    @Insert("INSERT INTO user_word_progress (user_id, word_id, type_id, starred, starred_at, created_at, updated_at) " +
            "VALUES (#{userId}, #{wordId}, #{typeId}, 1, NOW(), NOW(), NOW()) " +
            "ON DUPLICATE KEY UPDATE starred = 1, starred_at = NOW(), updated_at = NOW()")
    void starWord(@Param("userId") Long userId, @Param("wordId") Long wordId, @Param("typeId") Long typeId);

    /** 取消收藏（§4.7）：无进度行时 UPDATE 0 行，no-op。 */
    @Update("UPDATE user_word_progress SET starred = 0 " +
            "WHERE user_id = #{userId} AND word_id = #{wordId}")
    void unstarWord(@Param("userId") Long userId, @Param("wordId") Long wordId);

    /**
     * 复习 upsert（§5.1）：review_count +1、last_reviewed_at = NOW()；无进度行先建行（review_count=1）。
     * 防重由 checkin_records 的 uk_user_word_event_date 承担；进度表没有 idempotency_key 列。
     */
    @Insert("INSERT INTO user_word_progress (user_id, word_id, type_id, review_count, last_reviewed_at, created_at, updated_at) " +
            "VALUES (#{userId}, #{wordId}, #{typeId}, 1, NOW(), NOW(), NOW()) " +
            "ON DUPLICATE KEY UPDATE review_count = review_count + 1, last_reviewed_at = NOW(), updated_at = NOW()")
    void review(@Param("userId") Long userId, @Param("wordId") Long wordId, @Param("typeId") Long typeId);

    /** 撤销一次复习（§5.2）：下限 0，不撤销流水。 */
    @Update("UPDATE user_word_progress SET review_count = GREATEST(review_count - 1, 0) " +
            "WHERE user_id = #{userId} AND word_id = #{wordId}")
    void undoReview(@Param("userId") Long userId, @Param("wordId") Long wordId);

    /**
     * 练习 upsert（§5.3）：practice_count +1、last_practiced_at = NOW()；无进度行先建行（practice_count=1）。
     */
    @Insert("INSERT INTO user_word_progress (user_id, word_id, type_id, practice_count, last_practiced_at, created_at, updated_at) " +
            "VALUES (#{userId}, #{wordId}, #{typeId}, 1, NOW(), NOW(), NOW()) " +
            "ON DUPLICATE KEY UPDATE practice_count = practice_count + 1, last_practiced_at = NOW(), updated_at = NOW()")
    void practice(@Param("userId") Long userId, @Param("wordId") Long wordId, @Param("typeId") Long typeId);
}
