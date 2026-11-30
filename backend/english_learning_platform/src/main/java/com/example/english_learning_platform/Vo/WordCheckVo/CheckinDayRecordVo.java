package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 打卡日记录（接口文档 §7.2 records 数组项；§7.3 statistics 的 records 复用同一形状）：
 * { date, newWords, reviewWords, streak }，新在前。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckinDayRecordVo {
    /** 日期（LocalDate 序列化为 "YYYY-MM-DD"） */
    private LocalDate date;
    /** 当日 learn 流水词数（COUNT(DISTINCT word_id)） */
    private Long newWords;
    /** 当日 review 流水词数 */
    private Long reviewWords;
    /** 截至该日的连续打卡天数（实时计算） */
    private Long streak;
}
