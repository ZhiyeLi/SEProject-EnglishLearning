package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.Vo.WordCheckVo.ProgressVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TypeProgressVo;
import com.example.english_learning_platform.mapper.ProgressMapper;
import com.example.english_learning_platform.service.ProgressService;
import com.example.english_learning_platform.util.AsyncUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@Slf4j
public class ProgressServiceImpl implements ProgressService {
    @Autowired
    private ProgressMapper progressMapper;

    /** 单词打卡子服务专用线程池（并发查询改造，见 config/WordCheckAsyncConfig） */
    @Autowired
    @Qualifier("wordCheckExecutor")
    private Executor wordCheckExecutor;

    @Cacheable(cacheNames = "user:progress", key = "#userId")
    @Override
    public ProgressVo getProgressInfo(Long userId) {
        // 两个聚合查询互不依赖：并行执行，减少一次串行 DB 往返（缓存 miss 时的关键路径）
        CompletableFuture<List<TypeProgressVo>> rowsFuture = CompletableFuture.supplyAsync(
                () -> progressMapper.listPassedCountByType(userId), wordCheckExecutor);
        CompletableFuture<Long> practiceFuture = CompletableFuture.supplyAsync(
                () -> progressMapper.sumPracticeCount(userId), wordCheckExecutor);

        List<TypeProgressVo> rows = AsyncUtils.get(rowsFuture);
        Long totalPractice = AsyncUtils.get(practiceFuture);

        ProgressVo progressVo = new ProgressVo();
        long totalPassed = 0L;
        for (TypeProgressVo row : rows) {
            progressVo.put(row.getType(), row);
            totalPassed += row.getPassedCount();
        }
        progressVo.setTotalPassed(totalPassed);
        progressVo.setTotalPractice(totalPractice == null ? 0L : totalPractice);
        return progressVo;
    }

    @Cacheable(cacheNames = "user:progress", key = "#userId + ':total'")
    @Override
    public Long getTotalLearnedWords(Long userId) {
        return progressMapper.countPassedWords(userId);
    }
}
