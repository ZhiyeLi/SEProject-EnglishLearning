package com.example.english_learning_platform.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 单词打卡子服务专用线程池（并发编程深化改造）。
 *
 * 用途：单词打卡相关的几个聚合读接口（progress / today-status / statistics）在缓存 miss 时
 * 需要执行多条互不依赖的 SQL，词条缓存写回也需要并发 SET。这里提供一个独立、有界、可观测的
 * 线程池，避免占用 Spring 的公共 ForkJoinPool / 应用级 executor。
 *
 * 容量选择依据：
 *  - core=4 / max=8：I/O 密集任务，线程数略高于核数即可；且 8 条并发 SQL 远低于 HikariCP 的 20
 *    条最大连接、8 条并发 Redis SET 低于 Lettuce 的 16 条 max-active，不会打爆下游连接池；
 *  - queue=100：给短暂洪峰一个缓冲，超出后由 CallerRunsPolicy 回退到调用线程同步执行（保正确、牺牲并发）；
 *  - CallerRunsPolicy：拒绝时在调用线程执行——天然背压，绝不丢任务，也不把异常吞掉。
 */
@Configuration
@Slf4j
public class WordCheckAsyncConfig {

    @Bean(name = "wordCheckExecutor")
    public ThreadPoolTaskExecutor wordCheckExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("wordcheck-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 应用关闭时优雅收尾：等在途任务完成（最长 30s），避免数据库连接/事务被硬中断
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
