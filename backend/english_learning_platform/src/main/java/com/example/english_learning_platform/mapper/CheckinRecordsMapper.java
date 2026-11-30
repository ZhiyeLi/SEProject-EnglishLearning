package com.example.english_learning_platform.mapper;

import com.example.english_learning_platform.Vo.WordCheckVo.CheckinDayRecordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TypeStatVo;
import com.example.english_learning_platform.entity.wordCheck.CheckinRecords;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;

/**
 * checkin_records 流水表读写（接口文档 §2、子服务 B/E）。
 * 有效流水口径统一为 revoked_at IS NULL。
 */
@Mapper
public interface CheckinRecordsMapper {
    @Insert("INSERT INTO checkin_records (user_id, word_id, type_id, event_type, study_date, idempotency_key) " +
            "VALUES (#{userId}, #{wordId}, #{typeId}, #{eventType}, #{studyDate}, #{idempotencyKey}) " +
            "ON DUPLICATE KEY UPDATE record_id = record_id")
    int insertRecords(CheckinRecords record);

    /**
     * 撤销当天该词的 learn 流水（契约 §4.6）：只删当日 learn，历史流水与 review/practice 流水保留。
     * 重新打卡时 insertRecords 靠 uk_user_word_event_date 幂等重插。
     */
    @Delete("DELETE FROM checkin_records " +
            "WHERE user_id = #{userId} AND type_id = #{typeId} AND word_id = #{wordId} " +
            "AND event_type = 'learn' AND study_date = #{studyDate}")
    void revokeRecord(@Param("userId") Long userId, @Param("typeId") Long typeId,
                      @Param("wordId") Long wordId, @Param("studyDate") LocalDate studyDate);

    /**
     * 日聚合（§7.2 records / §7.3 statistics.records 共用）：按 study_date 倒序，
     * newWords = 当日 learn 流水 COUNT(DISTINCT word_id)，reviewWords = 当日 review 流水 COUNT(DISTINCT word_id)。
     */
    @Select("SELECT study_date AS date, " +
            "COUNT(DISTINCT CASE WHEN event_type = 'learn' THEN word_id END) AS newWords, " +
            "COUNT(DISTINCT CASE WHEN event_type = 'review' THEN word_id END) AS reviewWords " +
            "FROM checkin_records " +
            "WHERE user_id = #{userId} AND revoked_at IS NULL " +
            "GROUP BY study_date " +
            "ORDER BY study_date DESC " +
            "LIMIT #{limit}")
    List<CheckinDayRecordVo> listDayRecords(@Param("userId") Long userId, @Param("limit") int limit);

    /**
     * 全部有效打卡日期（任何 event_type），倒序——streak 连续天数计算的数据源。
     */
    @Select("SELECT DISTINCT study_date " +
            "FROM checkin_records " +
            "WHERE user_id = #{userId} AND revoked_at IS NULL " +
            "ORDER BY study_date DESC")
    List<LocalDate> listActiveDates(Long userId);

    /**
     * 指定日期的分词库统计（§7.2 typeStats）：learn/review 均为 COUNT(DISTINCT word_id)。
     * type_id 以别名 type 映射进 TypeStatVo.type，service 层用其组装字符串键。
     */
    @Select("SELECT type_id AS type, " +
            "COUNT(DISTINCT CASE WHEN event_type = 'learn' THEN word_id END) AS learn, " +
            "COUNT(DISTINCT CASE WHEN event_type = 'review' THEN word_id END) AS review " +
            "FROM checkin_records " +
            "WHERE user_id = #{userId} AND revoked_at IS NULL AND study_date = #{date} " +
            "GROUP BY type_id")
    List<TypeStatVo> listTypeStatsByDate(@Param("userId") Long userId, @Param("date") LocalDate date);

    /** 总打卡天数（§7.3 totalDays）：有效流水 DISTINCT study_date 数。 */
    @Select("SELECT COUNT(DISTINCT study_date) " +
            "FROM checkin_records " +
            "WHERE user_id = #{userId} AND revoked_at IS NULL")
    Long countActiveDays(Long userId);

    /** 累计学词数（§7.3 totalWords）：全部有效 learn 流水 DISTINCT word_id。 */
    @Select("SELECT COUNT(DISTINCT word_id) " +
            "FROM checkin_records " +
            "WHERE user_id = #{userId} AND revoked_at IS NULL AND event_type = 'learn'")
    Long countLearnedWordsByRecords(Long userId);

    /**
     * 同步 users.streak 落库列（§9：由 7.2/7.4 计算结果维护，供好友模块消费）。
     * 条件写：streak 未变化时不产生写操作（避免读接口写放大）。
     */
    @Update("UPDATE users SET streak = #{streak} " +
            "WHERE user_id = #{userId} AND (streak IS NULL OR streak <> #{streak})")
    int updateStreak(@Param("userId") Long userId, @Param("streak") Long streak);
}
