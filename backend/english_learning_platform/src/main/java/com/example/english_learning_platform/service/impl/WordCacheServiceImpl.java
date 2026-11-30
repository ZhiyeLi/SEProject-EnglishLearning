package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.dto.RedisDto.RedisWordDto;
import com.example.english_learning_platform.mapper.WordsMapper;
import com.example.english_learning_platform.service.WordCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@RequiredArgsConstructor
@Slf4j
public class WordCacheServiceImpl implements WordCacheService {
    private static final String WORD_KEY_PREFIX = "words:word:";

    private final RedisTemplate<String,Object> redisTemplate;

    private final WordsMapper wordsMapper;

    private final CacheManager cacheManager;

    /** 单词打卡子服务专用线程池（并发写回改造，见 config/WordCheckAsyncConfig） */
    @Autowired
    @Qualifier("wordCheckExecutor")
    private Executor wordCheckExecutor;

    @Override
    public Map<Long, RedisWordDto> getWordDetailsByIds(List<Long> wordIds){
        if(wordIds == null || wordIds.isEmpty()){
            return Collections.emptyMap();
        }

        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(wordIds));
        List<String> keys = distinctIds.stream().map(id -> WORD_KEY_PREFIX + id).toList();

        Map<Long,RedisWordDto> result = new LinkedHashMap<>();
        List<Long> missIds;
        try{
            List<Object> cacheValues = redisTemplate.opsForValue().multiGet(keys);
            missIds = new ArrayList<>();
            for(int i=0;i<distinctIds.size();i++){
                Object value =cacheValues==null?null:cacheValues.get(i);
                if(value instanceof RedisWordDto dto){
                    result.put(distinctIds.get(i),dto);
                }else{
                    missIds.add(distinctIds.get(i));
                }
            }
        }catch (Exception e){
            log.warn("Redis MGET 失败，全部回源 DB：{}", e.getMessage());
            missIds = distinctIds;
        }

        if(!missIds.isEmpty()){
            List<RedisWordDto> dbRows = wordsMapper.selectWordDetailsByIds(missIds);
            // 单线程先把结果填充进返回 Map（保证确定性顺序），写回缓存单独并行
            for(RedisWordDto dto:dbRows){
                result.put(dto.getWordId(),dto);
            }
            writeBackParallel(dbRows);
        }
        return result;
    }

    /**
     * 并行写回 Redis：miss 的词条逐个 SET，互不依赖（I/O 密集）。
     * 每个 SET 独立 try-catch 降级（写失败只记日志，缓存可回源重建）；
     * 提交到专用线程池而非 common ForkJoinPool（避免阻塞型 I/O 拖垮公共池）。
     */
    private void writeBackParallel(List<RedisWordDto> dbRows) {
        CompletableFuture<?>[] futures = dbRows.stream()
                .map(dto -> CompletableFuture.runAsync(() -> {
                    try {
                        redisTemplate.opsForValue().set(WORD_KEY_PREFIX + dto.getWordId(), dto);
                    } catch (Exception e) {
                        log.warn("词条写回 Redis 失败：wordId={}, err={}", dto.getWordId(), e.getMessage());
                    }
                }, wordCheckExecutor))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(futures).join();
    }

    @Override
    public void flushWordLibraryCache(){
        try (Cursor<String> cursor = redisTemplate.scan(
                ScanOptions.scanOptions().match(WORD_KEY_PREFIX + "*").count(1000).build())) {
            List<String> toDelete = new ArrayList<>();
            cursor.forEachRemaining(toDelete::add);
            if (!toDelete.isEmpty()) {
                redisTemplate.delete(toDelete);
            }
        } catch (Exception e) {
            log.warn("SCAN 删除词条缓存失败：{}", e.getMessage());
        }
        // 词库类型缓存 words:types 是 @Cacheable 的永久缓存，经 CacheManager 清掉
        try {
            Cache typesCache = cacheManager.getCache("words:types");
            if (typesCache != null) {
                typesCache.clear();
            }
        } catch (Exception e) {
            log.warn("清理 words:types 缓存失败：{}", e.getMessage());
        }
    }
}
