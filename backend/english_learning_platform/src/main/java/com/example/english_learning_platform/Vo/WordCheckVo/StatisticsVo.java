package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * GET /api/words/statistics 响应（接口文档 §7.3）：{ totalDays, totalWords, records }。
 * 需求：首页 streak 兜底（仅当今日未打卡时读 records[0].streak）。
 * totalDays/totalWords 前端不读（可为简化实现省略或置 0），但 records 必须返回（按日期倒序，建议近 30 天）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class StatisticsVo {
    private Long totalDays;
    private Long totalWords;
    /** 同 §7.2 records 形状，按日期倒序 */
    private List<CheckinDayRecordVo> records;
}
