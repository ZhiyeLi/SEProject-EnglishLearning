package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.Vo.WordCheckVo.CheckinDayRecordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.StatisticsVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TodayStatusVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TypeStatVo;
import com.example.english_learning_platform.mapper.CheckinRecordsMapper;
import com.example.english_learning_platform.service.CheckinRecordsService;
import com.example.english_learning_platform.util.AsyncUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
public class CheckinRecordsServiceImpl implements CheckinRecordsService {
    @Autowired
    private CheckinRecordsMapper checkinRecordsMapper;

    /** 单词打卡子服务专用线程池（并发查询改造，见 config/WordCheckAsyncConfig） */
    @Autowired
    @Qualifier("wordCheckExecutor")
    private Executor wordCheckExecutor;

    @Cacheable(cacheNames = "user:today-status", key = "#userId")
    @Override
    public TodayStatusVo getTodayStatusInfo(Long userId) {
        LocalDate today = LocalDate.now();

        // 三个互不依赖的查询并行：全量日期 / 近7天记录 / 今日分词库统计
        // （streak 依赖 activeDates、records 填充依赖 streak，故这两步留在 join 之后串行）
        CompletableFuture<List<LocalDate>> activeDatesFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.listActiveDates(userId), wordCheckExecutor);
        CompletableFuture<List<CheckinDayRecordVo>> recordsFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.listDayRecords(userId, 7), wordCheckExecutor);
        CompletableFuture<List<TypeStatVo>> typeStatsFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.listTypeStatsByDate(userId, today), wordCheckExecutor);

        List<LocalDate> activeDates = AsyncUtils.get(activeDatesFuture);
        Map<LocalDate, Long> streakByDate = computeStreaks(activeDates);
        boolean hasCheckedIn = activeDates.contains(today);

        List<CheckinDayRecordVo> records = AsyncUtils.get(recordsFuture);
        for (CheckinDayRecordVo record : records) {
            record.setStreak(streakByDate.getOrDefault(record.getDate(), 0L));
        }

        List<TypeStatVo> todayTypeStats = AsyncUtils.get(typeStatsFuture);
        Map<String, TypeStatVo> typeStats = new LinkedHashMap<>();
        for (TypeStatVo stat : todayTypeStats) {
            typeStats.put(stat.getType(), stat);
        }

        // 同步 users.streak
        checkinRecordsMapper.updateStreak(userId, currentStreak(streakByDate, today));

        return new TodayStatusVo(hasCheckedIn, records, typeStats);
    }

    @Cacheable(cacheNames = "user:statistics", key = "#userId")
    @Override
    public StatisticsVo getStatistics(Long userId) {
        // 四个互不依赖的查询并行：近30天记录 / 全量日期 / 总天数 / 总词数
        CompletableFuture<List<CheckinDayRecordVo>> recordsFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.listDayRecords(userId, 30), wordCheckExecutor);
        CompletableFuture<List<LocalDate>> activeDatesFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.listActiveDates(userId), wordCheckExecutor);
        CompletableFuture<Long> totalDaysFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.countActiveDays(userId), wordCheckExecutor);
        CompletableFuture<Long> totalWordsFuture = CompletableFuture.supplyAsync(
                () -> checkinRecordsMapper.countLearnedWordsByRecords(userId), wordCheckExecutor);

        // streak 依赖 activeDates 结果、records 填充依赖 streak —— 这两步在 join 之后串行
        Map<LocalDate, Long> streakByDate = computeStreaks(AsyncUtils.get(activeDatesFuture));
        List<CheckinDayRecordVo> records = AsyncUtils.get(recordsFuture);
        for (CheckinDayRecordVo record : records) {
            record.setStreak(streakByDate.getOrDefault(record.getDate(), 0L));
        }

        Long totalDays = AsyncUtils.get(totalDaysFuture);
        Long totalWords = AsyncUtils.get(totalWordsFuture);
        return new StatisticsVo(totalDays, totalWords, records);
    }

    @Cacheable(cacheNames = "user:consecutive-days", key = "#userId")
    @Override
    public Long getConsecutiveDays(Long userId) {
        List<LocalDate> activeDates = checkinRecordsMapper.listActiveDates(userId);
        Map<LocalDate, Long> streakByDate = computeStreaks(activeDates);
        long streak = currentStreak(streakByDate, LocalDate.now());
        checkinRecordsMapper.updateStreak(userId, streak);
        return streak;
    }

    private long currentStreak(Map<LocalDate, Long> streakByDate, LocalDate today) {
        if (streakByDate.containsKey(today)) {
            return streakByDate.get(today);
        }
        return streakByDate.getOrDefault(today.minusDays(1), 0L);
    }

    private Map<LocalDate, Long> computeStreaks(List<LocalDate> datesDesc) {
        Map<LocalDate, Long> streakByDate = new LinkedHashMap<>();
        long run = 0L;
        LocalDate prev = null;
        for (int i = datesDesc.size() - 1; i >= 0; i--) {
            LocalDate date = datesDesc.get(i);
            run = (prev != null && prev.plusDays(1).equals(date)) ? run + 1 : 1L;
            streakByDate.put(date, run);
            prev = date;
        }
        return streakByDate;
    }
}
