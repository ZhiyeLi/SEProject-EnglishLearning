package com.example.english_learning_platform.service;

import com.example.english_learning_platform.Vo.WordCheckVo.StatisticsVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TodayStatusVo;

public interface CheckinRecordsService {
    TodayStatusVo getTodayStatusInfo(Long userId);

    StatisticsVo getStatistics(Long userId);

    Long getConsecutiveDays(Long userId);
}
