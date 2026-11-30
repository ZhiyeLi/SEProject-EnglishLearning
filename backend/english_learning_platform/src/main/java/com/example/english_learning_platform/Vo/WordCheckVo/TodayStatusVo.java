package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * GET /api/words/today-status 响应（接口文档 §7.2）：{ hasCheckedIn, records, typeStats }。
 * 前端消费切片：首页读 hasCheckedIn、records[0].{newWords, reviewWords, streak}；Profile 读 typeStats。
 * records 至少返回最近 1 条（建议近 7 天）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TodayStatusVo {
    /** 今天是否存在任何有效流水 */
    private Boolean hasCheckedIn;
    /** 打卡日记录，新在前 */
    private List<CheckinDayRecordVo> records;
    /** 以 typeId 字符串为键的当日词库维度统计 */
    private Map<String, TypeStatVo> typeStats;
}
