package com.example.english_learning_platform.mapper;

import com.example.english_learning_platform.Vo.WordCheckVo.WordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordsTypeVo;
import com.example.english_learning_platform.dto.RedisDto.RedisWordDto;
import com.example.english_learning_platform.dto.wordcheckDto.WordProgressRow;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface WordsMapper {
    @Select("Select * from word_types")
    List<WordsTypeVo> getTypes();

    @Select("Select type_id from user_selected_types where user_id=#{userId}")
    Long selectedType(@Param("userId") Long userId);

    /** 一人一条（uk_user 唯一键）upsert：存在则覆盖 type_id 与 selected_date。 */
    @Insert("INSERT INTO user_selected_types (user_id, type_id, selected_date) " +
            "VALUES (#{userId}, #{typeId}, #{time}) " +
            "ON DUPLICATE KEY UPDATE type_id = #{typeId}, selected_date = #{time}")
    void setSelectedType(
            @Param("typeId") Long typeId,
            @Param("userId") Long userId,
            @Param("time") LocalDate time
    );

    // 三个轻量查询（XML 中实现）。多参数方法显式加 @Param——
    // XML 里的 #{userId}/#{typeId}/#{today} 才能可靠按名字绑定，不依赖编译器的 -parameters 参数。
    List<WordProgressRow> selectPassedRows(@Param("userId") Long userId);

    /**
     * 记忆本分页查询：词级行（每词一行，user_word_progress），可选筛选：
     * typeIds（词汇类型）、posKeys（词性原始键，按词的首义项）、starred / reviewed（null=不筛）。
     * posNegate=true 时词性筛选取「排除」（用于"其他"类别：pos 不在键集或无词性行）。
     * 配合 PageHelper.startPage 使用；排序 passed_at DESC（今日打卡词自然排最前）。
     */
    List<WordProgressRow> selectPassedPage(@Param("userId") Long userId,
                                           @Param("typeIds") List<Long> typeIds,
                                           @Param("posKeys") List<String> posKeys,
                                           @Param("posNegate") Boolean posNegate,
                                           @Param("starred") Boolean starred,
                                           @Param("reviewed") Boolean reviewed);

    List<Long> selectUnpassedWordIds(@Param("userId") Long userId, @Param("typeId") Long typeId);

    List<WordProgressRow> selectTodayLearnRows(@Param("userId") Long userId, @Param("typeId") Long typeId,
                                               @Param("today") LocalDate today);

    /** 按 wordId 批量查词条内容（words 一行 + word_senses 多行，嵌套 resultMap 分组进 senses 数组） */
    List<RedisWordDto> selectWordDetailsByIds(@Param("wordIds") List<Long> wordIds);
}
