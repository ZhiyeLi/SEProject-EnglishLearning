package com.example.english_learning_platform.mapper;

import com.example.english_learning_platform.Vo.WordCheckVo.TypeProgressVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * /progress 统计聚合查询（接口文档 §7.1）。
 */
@Mapper
public interface ProgressMapper {

    /**
     * 按词库统计已打卡词数：passed_at 非 NULL 的拼写级去重词数（COUNT(DISTINCT word_id)），
     * 走索引 idx_progress_user_type(user_id, type_id, passed_at)。
     * type_id 以别名 type 映射进 TypeProgressVo.type，service 层用其组装 map 键。
     */
    @Select("SELECT type_id AS type, COUNT(DISTINCT word_id) AS passedCount " +
            "FROM user_word_progress " +
            "WHERE user_id = #{userId} AND passed_at IS NOT NULL " +
            "GROUP BY type_id")
    List<TypeProgressVo> listPassedCountByType(Long userId);

    /**
     * totalPractice = 该用户全部进度行 SUM(practice_count)（供「每练习 100 词休息提醒」）。
     * 不加 passed_at 过滤——练习口径与打卡互相独立。
     */
    @Select("SELECT COALESCE(SUM(practice_count), 0) " +
            "FROM user_word_progress " +
            "WHERE user_id = #{userId}")
    Long sumPracticeCount(Long userId);

    /**
     * 累计学词数（接口文档 §7.5）：passed_at 非 NULL 的拼写级去重词数。
     */
    @Select("SELECT COUNT(DISTINCT word_id) " +
            "FROM user_word_progress " +
            "WHERE user_id = #{userId} AND passed_at IS NOT NULL")
    Long countPassedWords(Long userId);
}
