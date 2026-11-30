package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.Vo.WordCheckVo.WordPageVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordsTypeVo;
import com.example.english_learning_platform.constant.Default;
import com.example.english_learning_platform.dto.RedisDto.RedisWordDto;
import com.example.english_learning_platform.dto.RedisDto.RedisWordSenseDto;
import com.example.english_learning_platform.dto.wordcheckDto.PracticeDto;
import com.example.english_learning_platform.dto.wordcheckDto.ReviewDto;
import com.example.english_learning_platform.dto.wordcheckDto.UndoReviewDto;
import com.example.english_learning_platform.dto.wordcheckDto.WordProgressRow;
import com.example.english_learning_platform.entity.wordCheck.CheckinRecords;
import com.example.english_learning_platform.mapper.CheckinRecordsMapper;
import com.example.english_learning_platform.mapper.UserWordProgressMapper;
import com.example.english_learning_platform.mapper.WordsMapper;
import com.example.english_learning_platform.service.WordCacheService;
import com.example.english_learning_platform.service.WordsService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 单词打卡主服务（Redis 缓存改造后）。
 *
 * 读路径：
 *  - 静态数据（词库类型、词条内容）走 Redis：词条按 wordId 永久缓存，
 *    /passed、/unpassed、/today-words 为「用户态表轻量 wordId 查询 → MGET 批量取词条
 *    → 组装 WordVo 义项级扁平行」，用户态表不再与静态词库大表 JOIN。
 *  - 用户态数据（已选词库/进度/统计）用 @Cacheable 短 TTL 缓存，写接口主动失效。
 *
 * 写路径（Cache-Aside「先更新 DB，事务提交后再失效缓存」）：
 *  - DB 提交后（afterCommit）才失效缓存 / 维护今日已打卡 Set——避免「事务回滚了
 *    缓存却已删」与「未提交就删、被并发读回填旧值」两类不一致。
 *  - 入口用 Redis 锁（SET NX EX）拦并发双击，幂等键（SETNX idem:*）拦重复提交；
 *    DB 唯一键（uk_user_word_event_date / uk_user_idempotency）仍是兜底防线。
 *  - 所有 Redis 操作均可降级：Redis 挂了只记日志，主流程（DB 读写）不受影响。
 *
 * 详见 docs/单词打卡服务_Redis缓存改造总结书.md。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class WordsServiceImpl implements WordsService {
    @Autowired
    private WordsMapper wordsMapper;

    @Autowired
    private UserWordProgressMapper userWordProgressMapper;

    @Autowired
    private CheckinRecordsMapper checkinRecordsMapper;

    private final WordCacheService wordCacheService;
    private final CacheManager cacheManager;
    private final RedisTemplate<String, Object> redisTemplate;

    // key 显式指定：缺省 SimpleKey 会生成「words:types::SimpleKey []」（含空格方括号）的畸形键
    @Cacheable(cacheNames = "words:types", key = "'all'")
    @Override
    public List<WordsTypeVo> getTypes() {
        return wordsMapper.getTypes();
    }

    @Cacheable(cacheNames = "user:selected-type", key = "#userId")
    @Override
    public Long selectedType(Long userId) {
        return wordsMapper.selectedType(userId);
    }

    @CacheEvict(cacheNames = "user:selected-type", key = "#userId")
    @Override
    public void setSelectedType(Long typeId, Long userId) {
        // 单条 upsert：一人一条（uk_user 唯一键），消除 judge+分支 的并发竞态窗口
        wordsMapper.setSelectedType(typeId, userId, LocalDate.now());
    }

    @Override
    public List<WordVo> getPassedWords(Long userId){
        List<WordProgressRow> rows = wordsMapper.selectPassedRows(userId);
        if(rows.isEmpty()){
            return Collections.emptyList();
        }
        Map<Long, RedisWordDto> wordMap = wordCacheService.getWordDetailsByIds(
                rows.stream().map(WordProgressRow::getWordId).toList());

        return assemblePassedParallel(rows, wordMap);
    }

    @Override
    public WordPageVo getPassedWordsPage(Long userId, int page, int pageSize,
                                         List<Long> typeIds, List<String> posCategories,
                                         Boolean starred, Boolean reviewed) {
        PosFilter posFilter = resolvePosFilter(posCategories);

        PageInfo<WordProgressRow> pageInfo = PageHelper.startPage(page, pageSize)
                .doSelectPageInfo(() -> wordsMapper.selectPassedPage(
                        userId, typeIds, posFilter.keys, posFilter.negate, starred, reviewed));

        WordPageVo result = new WordPageVo();
        result.setTotal(pageInfo.getTotal());
        result.setPage(pageInfo.getPageNum());
        result.setPageSize(pageInfo.getPageSize());
        result.setTotalPages(pageInfo.getPages());

        List<WordProgressRow> rows = pageInfo.getList();
        if (rows.isEmpty()) {
            result.setList(Collections.emptyList());
            return result;
        }

        Map<Long, RedisWordDto> wordMap = wordCacheService.getWordDetailsByIds(
                rows.stream().map(WordProgressRow::getWordId).toList());
        result.setList(assemblePassedParallel(rows, wordMap));
        return result;
    }

    /**
     * 词性类别名 → 原始 pos 键（与前端 WordNotebook.vue 的 POS_CATEGORIES 固定映射一致）。
     * 未知类别名抛业务异常，由 controller 转可读 message。
     */
    private static final Map<String, List<String>> POS_CATEGORY_KEYS = Map.of(
            "名词", List.of("n", "noun"),
            "动词", List.of("v", "vt", "vi", "verb"),
            "形容词", List.of("adj", "a"),
            "副词", List.of("adv", "ad"),
            "代词", List.of("pron"),
            "介词", List.of("prep"),
            "连词", List.of("conj"),
            "数词", List.of("num"),
            "冠词", List.of("art"),
            "感叹词", List.of("int", "interj")
    );

    /** 词性筛选解析结果：keys=参与匹配的原始键集；negate=true 表示「排除」语义（"其他"类别） */
    private record PosFilter(List<String> keys, boolean negate) {
        private static final PosFilter NONE = new PosFilter(null, false);
    }

    /**
     * 前端词性多选并集 → SQL 条件：
     *  - 未选「其他」：pos_raw IN (选中类别的键并集)
     *  - 选中「其他」：等价于排除所有未选中类别的键（无词性行也归「其他」）；
     *    若 10 个固定类别全选中则不筛。
     */
    private PosFilter resolvePosFilter(List<String> posCategories) {
        if (posCategories == null || posCategories.isEmpty()) {
            return PosFilter.NONE;
        }
        Set<String> selected = new HashSet<>(posCategories);
        boolean posOther = selected.remove("其他");

        List<String> selectedKeys = new ArrayList<>();
        for (String category : selected) {
            List<String> mapped = POS_CATEGORY_KEYS.get(category);
            if (mapped == null) {
                throw new IllegalArgumentException("无效的词性筛选：" + category);
            }
            selectedKeys.addAll(mapped);
        }

        if (!posOther) {
            return selectedKeys.isEmpty() ? PosFilter.NONE : new PosFilter(selectedKeys, false);
        }

        // 排除未选中类别的键；全部固定类别都选中时无需词性条件
        List<String> excludedKeys = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : POS_CATEGORY_KEYS.entrySet()) {
            if (!selected.contains(entry.getKey())) {
                excludedKeys.addAll(entry.getValue());
            }
        }
        return excludedKeys.isEmpty() ? PosFilter.NONE : new PosFilter(excludedKeys, true);
    }

    @Override
    public List<WordVo> getUnpassedWords(Long userId, Long typeId) {
        List<Long> wordIds = wordsMapper.selectUnpassedWordIds(userId,typeId);
        if (wordIds.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, RedisWordDto> wordMap = wordCacheService.getWordDetailsByIds(wordIds);

        return assembleUnpassedParallel(wordIds, wordMap);
    }

    @Override
    public List<WordVo> getTodayPassedWords(Long userId, Long typeId) {
        List<WordProgressRow> rows = wordsMapper.selectTodayLearnRows(userId,typeId,LocalDate.now());
        if(rows.isEmpty()){
            return Collections.emptyList();
        }
        Map<Long, RedisWordDto> wordMap = wordCacheService.getWordDetailsByIds(
                rows.stream().map(WordProgressRow::getWordId).toList());

        return assemblePassedParallel(rows, wordMap);
    }

    private List<WordVo> toWordVos(RedisWordDto dto,WordProgressRow progress){
        List<RedisWordSenseDto> senses = dto.getSenses();
        if(senses == null || senses.isEmpty()){
            return Collections.emptyList();
        }
        List<RedisWordSenseDto> sorted = new ArrayList<>(senses);
        sorted.sort(Comparator.comparing(RedisWordSenseDto::getSortOrder,
                Comparator.nullsLast(Comparator.naturalOrder())));

        List<WordVo> rows = new ArrayList<>(sorted.size());
        for(RedisWordSenseDto sense : sorted){
            WordVo vo = new WordVo();
            vo.setWordId(dto.getWordId());
            vo.setWord(dto.getWord());
            vo.setTypeId(dto.getTypeId());
            vo.setPartOfSpeech(sense.getPartOfSpeech());
            vo.setDefinition(sense.getDefinition());
            vo.setPhonetic(sense.getPhonetic());
            vo.setExample(sense.getExample());
            vo.setImageUrl(dto.getImageUrl());
            vo.setAudioUrl(sense.getAudioUrl());
            if (progress != null) {
                vo.setStarred(progress.getStarred());
                vo.setReviewCount(progress.getReviewCount());
                vo.setPracticeCount(progress.getPracticeCount());
            }
            rows.add(vo);
        }
            return rows;
    }

    /**
     * 并行组装「带进度」的单词行（passed / today-words 共用）。
     * 每个词的义项排序 + VO 构造是纯 CPU 计算、互不共享可变状态 → 并行流加速；
     * IntStream.range 有序 + flatMap 保持顺序 → 结果行序与串行版完全一致。
     */
    private List<WordVo> assemblePassedParallel(List<WordProgressRow> rows, Map<Long, RedisWordDto> wordMap) {
        return IntStream.range(0, rows.size())
                .parallel()
                .mapToObj(i -> toWordVosOrEmpty(wordMap.get(rows.get(i).getWordId()), rows.get(i)))
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    /** 并行组装「无进度」的单词行（unpassed 专用，不携带进度字段）。 */
    private List<WordVo> assembleUnpassedParallel(List<Long> wordIds, Map<Long, RedisWordDto> wordMap) {
        return IntStream.range(0, wordIds.size())
                .parallel()
                .mapToObj(i -> toWordVosOrEmpty(wordMap.get(wordIds.get(i)), null))
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    private List<WordVo> toWordVosOrEmpty(RedisWordDto dto, WordProgressRow progress) {
        if (dto == null) {
            return Collections.emptyList();
        }
        return toWordVos(dto, progress);
    }

    @Transactional
    @Override
    public void markPassed(Long userId, Long typeId, Long wordId) {
        if (!tryAcquireActionLock(userId, wordId, "learn")) {
            throw new IllegalStateException("操作处理中，请勿重复提交");
        }
        LocalDate today = LocalDate.now();

        userWordProgressMapper.upsertPassed(userId, wordId, typeId);

        CheckinRecords record = new CheckinRecords();
        record.setUserId(userId);
        record.setWordId(wordId);
        record.setTypeId(typeId);
        record.setEventType(Default.EVENT_TYPE_0);
        record.setStudyDate(today);
        checkinRecordsMapper.insertRecords(record);

        afterCommit(() -> {
            saddTodayWord(userId, wordId, today);
            evictUserCaches(userId);
        });
    }

    @Transactional
    @Override
    public void unmarkPassed(Long userId, Long typeId, Long wordId) {
        if (!tryAcquireActionLock(userId, wordId, "unlearn")) {
            throw new IllegalStateException("操作处理中，请勿重复提交");
        }

        LocalDate today = LocalDate.now();   // 同上：流水删除与 SREM 共用同一日期

        userWordProgressMapper.unmarkPassed(userId, typeId, wordId);
        checkinRecordsMapper.revokeRecord(userId, typeId, wordId, today);

        afterCommit(() -> {
            sremTodayWord(userId, wordId, today);   // 今日集合镜像 -1（SREM）
            evictUserCaches(userId);
        });
    }

    @Override
    public void starWord(Long userId, Long typeId, Long wordId) {
        userWordProgressMapper.starWord(userId, wordId, typeId);
    }

    @Override
    public void unstarWord(Long userId, Long wordId) {
        userWordProgressMapper.unstarWord(userId, wordId);
    }

    @Transactional
    @Override
    public void review(Long userId, ReviewDto reviewDto) {
        String idempotencyKey = reviewDto.getIdempotencyKey();

        if (isNotBlank(idempotencyKey) && idempotencyKeyAlreadyProcessed(userId, idempotencyKey)) {
            log.info("幂等键命中，跳过重复提交：userId={}, idempotencyKey={}", userId, idempotencyKey);
            return;
        }
        // 2) 并发双击锁：SET lock:* NX EX 3
        if (!tryAcquireActionLock(userId, reviewDto.getWordId(), "review")) {
            throw new IllegalStateException("操作处理中，请勿重复提交");
        }

        userWordProgressMapper.review(userId, reviewDto.getWordId(), reviewDto.getTypeId());

        CheckinRecords record = new CheckinRecords();
        record.setUserId(userId);
        record.setWordId(reviewDto.getWordId());
        record.setTypeId(reviewDto.getTypeId());
        record.setEventType(Default.EVENT_TYPE_1);
        record.setStudyDate(LocalDate.now());
        record.setIdempotencyKey(idempotencyKey);
        checkinRecordsMapper.insertRecords(record);

        afterCommit(() -> {
            // 3) DB 提交成功后才登记幂等键（SET NX EX 24h），避免「拦截了但 DB 没写成」的空登记
            if (isNotBlank(idempotencyKey)) {
                markIdempotent(userId, idempotencyKey);
            }
            evictUserCaches(userId);          // review 影响 progress/today-status/statistics/streak
        });
    }

    @Override
    public void undoReview(Long userId, UndoReviewDto undoReviewDto) {
        if (!tryAcquireActionLock(userId, undoReviewDto.getWordId(), "undo-review")) {
            throw new IllegalStateException("操作处理中，请勿重复提交");
        }
        userWordProgressMapper.undoReview(userId, undoReviewDto.getWordId());
        afterCommit(() -> evictProgressCache(userId));
    }

    @Transactional
    @Override
    public void practice(Long userId, PracticeDto practiceDto) {
        String idempotencyKey = practiceDto.getIdempotencyKey();
        Long wordId = practiceDto.getWordId();
        Long typeId = practiceDto.getTypeId();

        if (isNotBlank(idempotencyKey) && idempotencyKeyAlreadyProcessed(userId, idempotencyKey)) {
            log.info("幂等键命中，跳过重复提交：userId={}, idempotencyKey={}", userId, idempotencyKey);
            return;
        }
        if (!tryAcquireActionLock(userId, wordId, "practice")) {
            throw new IllegalStateException("操作处理中，请勿重复提交");
        }

        userWordProgressMapper.practice(userId, wordId, typeId);

        CheckinRecords record = new CheckinRecords();
        record.setUserId(userId);
        record.setWordId(wordId);
        record.setTypeId(typeId);
        record.setEventType(Default.EVENT_TYPE_2);
        record.setStudyDate(LocalDate.now());
        record.setIdempotencyKey(idempotencyKey);
        checkinRecordsMapper.insertRecords(record);

        afterCommit(() -> {
            if (isNotBlank(idempotencyKey)) {
                markIdempotent(userId, idempotencyKey);
            }
            evictUserCaches(userId);          // practice 影响 totalPractice + 今日流水统计
        });
    }

    private void evictUserCaches(Long userId) {
        evictProgressCache(userId);
        evict(cacheManager.getCache("user:today-status"), userId);
        evict(cacheManager.getCache("user:statistics"), userId);
        evict(cacheManager.getCache("user:consecutive-days"), userId);
    }

    private void evictProgressCache(Long userId) {
        Cache progress = cacheManager.getCache("user:progress");
        if (progress != null) {
            evict(progress, userId);
            evict(progress, userId + ":total");
        }
    }

    private void evict(Cache cache, Object key) {
        try {
            if (cache != null) {
                cache.evict(key);
            }
        } catch (Exception e) {
            log.warn("Redis 失效失败，靠 TTL 兜底。cache={}, key={}, err={}",
                    cache.getName(), key, e.getMessage());
        }
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private String todaySetKey(Long userId, LocalDate today) {
        return "user:" + userId + ":today:"
                + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ":learned";
    }

    private void saddTodayWord(Long userId, Long wordId, LocalDate today) {
        String key = todaySetKey(userId, today);
        try {
            redisTemplate.opsForSet().add(key, String.valueOf(wordId));
        } catch (Exception e) {
            log.warn("今日已打卡集合 SADD 失败（Set 只是镜像，DB 仍为事实源）：{}", e.getMessage());
            return;
        }
        try {
            redisTemplate.expireAt(key, today.plusDays(1)
                    .atStartOfDay(ZoneId.systemDefault()).toInstant());
        } catch (Exception e) {
            // SADD 与 EXPIREAT 是两条独立命令：EXPIREAT 失败会留下无 TTL 的永久 key（每日泄漏一个）。
            // 补救：删除该 key 放弃本次镜像（镜像非事实源，下一次 SADD 会重建）。
            log.warn("今日已打卡集合 EXPIREAT 失败，删除 key 防永久泄漏：key={}, err={}", key, e.getMessage());
            try {
                redisTemplate.delete(key);
            } catch (Exception ignored) {
                // 删也失败：接受泄漏（Redis 抖动场景，靠下次 SADD 后的 EXPIREAT 恢复 TTL）
            }
        }
    }

    private void sremTodayWord(Long userId, Long wordId, LocalDate today) {
        try {
            redisTemplate.opsForSet().remove(todaySetKey(userId, today), String.valueOf(wordId));
        } catch (Exception e) {
            log.warn("今日已打卡集合 SREM 失败（Set 只是镜像，DB 仍为事实源）：{}", e.getMessage());
        }
    }


    private boolean tryAcquireActionLock(Long userId, Long wordId, String action) {
        String key = "lock:word:" + userId + ":" + wordId + ":" + action;
        try {
            Boolean ok = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", Duration.ofSeconds(3));
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("Redis 锁不可用，跳过拦截（DB 唯一键兜底）：{}", e.getMessage());
            return true;
        }
    }

    private boolean idempotencyKeyAlreadyProcessed(Long userId, String idempotencyKey) {
        try {
            return Boolean.TRUE.equals(
                    redisTemplate.hasKey("idem:" + userId + ":" + idempotencyKey));
        } catch (Exception e) {
            log.warn("幂等键检查不可用，跳过拦截：{}", e.getMessage());
            return false;
        }
    }

    private boolean markIdempotent(Long userId, String idempotencyKey) {
        try {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(
                    "idem:" + userId + ":" + idempotencyKey, "1", Duration.ofHours(24));
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("幂等键登记失败（DB uk_user_idempotency 兜底）：{}", e.getMessage());
            return false;
        }
    }

    private boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }
}
