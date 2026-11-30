package com.example.english_learning_platform.controller;

import com.example.english_learning_platform.Vo.WordCheckVo.ProgressVo;
import com.example.english_learning_platform.Vo.WordCheckVo.StatisticsVo;
import com.example.english_learning_platform.Vo.WordCheckVo.TodayStatusVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordPageVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordsTypeVo;
import com.example.english_learning_platform.dto.wordcheckDto.PracticeDto;
import com.example.english_learning_platform.dto.wordcheckDto.ReviewDto;
import com.example.english_learning_platform.dto.wordcheckDto.UndoReviewDto;
import com.example.english_learning_platform.result.Result;
import com.example.english_learning_platform.service.CheckinRecordsService;
import com.example.english_learning_platform.service.ProgressService;
import com.example.english_learning_platform.service.WordCacheService;
import com.example.english_learning_platform.service.WordsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/words")
public class WordsController {
    @Autowired
    private WordsService wordsService;

    @Autowired
    private ProgressService progressService;

    @Autowired
    private CheckinRecordsService checkinRecordsService;

    @Autowired
    private WordCacheService wordCacheService;

    @GetMapping("/types")
    public Result<List<WordsTypeVo>> getTypes(){
        List<WordsTypeVo> wordsTypeVo = wordsService.getTypes();
        return Result.success(wordsTypeVo);
    }

    @GetMapping("/selected-type")
    public Result<Long> selectedType(@RequestAttribute("userId") Long userId){
        Long data=wordsService.selectedType(userId);
        return  Result.success(data);
    }

    @PostMapping("/set-selected-type")
    public Result setSelectedType(@RequestAttribute("userId") Long userId,
                                  @RequestBody Map<String,Long> params){
        Long typeId = params.get("typeId");
        wordsService.setSelectedType(typeId,userId);
        return Result.success();
    }

    @GetMapping("/passed")
    public Result<List<WordVo>> getPassedWords(@RequestAttribute("userId") Long userId){
        List<WordVo> wordVos = wordsService.getPassedWords(userId);
        return Result.success(wordVos);
    }

    /**
     * 记忆本分页查询（词级分页，PageHelper）。
     * 参数：page/pageSize（默认 1/20，pageSize 上限 100）、
     * typeIds（逗号分隔的词汇类型 id）、pos（逗号分隔的词性类别名）、
     * starred（starred/unstarred）、reviewed（reviewed/unreviewed），均可选。
     */
    @GetMapping("/passed/page")
    public Result<WordPageVo> getPassedWordsPage(@RequestAttribute("userId") Long userId,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int pageSize,
                                                 @RequestParam(required = false) String typeIds,
                                                 @RequestParam(required = false) String pos,
                                                 @RequestParam(required = false) String starred,
                                                 @RequestParam(required = false) String reviewed) {
        try {
            if (page < 1) {
                throw new IllegalArgumentException("页码不能小于 1");
            }
            if (pageSize < 1 || pageSize > 100) {
                throw new IllegalArgumentException("每页数量必须在 1-100 之间");
            }
            return Result.success(wordsService.getPassedWordsPage(userId,
                    page, pageSize,
                    parseLongList(typeIds, "词汇类型"),
                    parseNameList(pos),
                    parseToggleFlag(starred, "starred"),
                    parseToggleFlag(reviewed, "reviewed")));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    /** "1,2,3" → [1,2,3]；空白 → null；非法数字抛业务异常 */
    private List<Long> parseLongList(String raw, String label) {
        List<String> parts = splitTrim(raw);
        if (parts.isEmpty()) {
            return null;
        }
        List<Long> ids = new ArrayList<>(parts.size());
        for (String part : parts) {
            try {
                ids.add(Long.parseLong(part));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("无效的" + label + "筛选参数");
            }
        }
        return ids;
    }

    /** "名词,动词" → [名词, 动词]；空白 → null */
    private List<String> parseNameList(String raw) {
        return splitTrim(raw);
    }

    /** "starred"→true / "unstarred"→false；两项都有或空白 → null（不筛）；非法值抛异常 */
    private Boolean parseToggleFlag(String raw, String label) {
        List<String> parts = splitTrim(raw);
        if (parts.isEmpty()) {
            return null;
        }
        String on = label.equals("starred") ? "starred" : "reviewed";
        String off = label.equals("starred") ? "unstarred" : "unreviewed";
        boolean hasOn = parts.contains(on);
        boolean hasOff = parts.contains(off);
        if (hasOn && hasOff) {
            return null;
        }
        if (hasOn) {
            return Boolean.TRUE;
        }
        if (hasOff) {
            return Boolean.FALSE;
        }
        throw new IllegalArgumentException("无效的筛选参数：" + raw);
    }

    private List<String> splitTrim(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        List<String> parts = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                parts.add(trimmed);
            }
        }
        return parts;
    }

    @GetMapping("/unpassed")
    public  Result<List<WordVo>> getUnpassedWords(@RequestAttribute("userId") Long userId,
                                                  @RequestParam Long typeId){
        List<WordVo> wordVos = wordsService.getUnpassedWords(userId,typeId);
        return Result.success(wordVos);
    }

    @GetMapping("/today-words")
    public Result<List<WordVo>> getTodayPassedWords(@RequestAttribute("userId") Long userId,
                                                    @RequestParam(required = false) Long typeId){
        List<WordVo> wordVos = wordsService.getTodayPassedWords(userId, typeId);
        return Result.success(wordVos);
    }

    @PostMapping("/mark-passed")
    public Result markPassed(@RequestAttribute("userId") Long userId,
                             @RequestBody Map<String,Long> params){
        Long typeId=params.get("typeId");
        Long wordId=params.get("wordId");
        try {
            wordsService.markPassed(userId, typeId, wordId);
            return Result.success();
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/unmark-passed")
    public Result unmarkPassed(@RequestAttribute("userId") Long userId,
                                 @RequestBody Map<String,Long> params){
        Long typeId=params.get("typeId");
        Long wordId=params.get("wordId");
        try {
            wordsService.unmarkPassed(userId, typeId, wordId);
            return Result.success();
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/star")
    public Result starWord(@RequestAttribute("userId") Long userId,
                           @RequestBody Map<String,Long> params){
        Long typeId=params.get("typeId");
        Long wordId=params.get("wordId");
        wordsService.starWord(userId,typeId,wordId);
        return Result.success();
    }

    @PostMapping("/unstar")
    public Result unstarWord(@RequestAttribute("userId") Long userId,
                           @RequestBody Map<String,Long> params){
        Long wordId=params.get("wordId");
        wordsService.unstarWord(userId,wordId);
        return Result.success();
    }

    @PostMapping("/review")
    public Result review(@RequestAttribute("userId") Long userId,
                         @RequestBody ReviewDto reviewDto){
        try {
            wordsService.review(userId, reviewDto);
            return Result.success();
        } catch (IllegalStateException e) {
            // Redis 锁拦截并发双击（幂等键命中则静默成功，不会走到这里）
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/review/undo")
    public Result undoReview(@RequestAttribute("userId") Long userId,
                             @RequestBody UndoReviewDto undoReviewDto){
        try {
            wordsService.undoReview(userId, undoReviewDto);
            return Result.success();
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/practice")
    public Result practice(@RequestAttribute("userId") Long userId,
                         @RequestBody PracticeDto practiceDto){
        try {
            wordsService.practice(userId, practiceDto);
            return Result.success();
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/progress")
    public Result<ProgressVo> getProgressInfo(@RequestAttribute("userId") Long userId){
        ProgressVo progressVo = progressService.getProgressInfo(userId);
        return Result.success(progressVo);
    }

    @GetMapping("/today-status")
    public Result<TodayStatusVo> getTodayStatusInfo(@RequestAttribute("userId") Long userId){
        TodayStatusVo todayStatusVo = checkinRecordsService.getTodayStatusInfo(userId);
        return Result.success(todayStatusVo);
    }

    @GetMapping("/statistics")
    public Result<StatisticsVo> getStatistics(@RequestAttribute("userId") Long userId){
        StatisticsVo statisticsVo = checkinRecordsService.getStatistics(userId);
        return Result.success(statisticsVo);
    }

    @GetMapping("/consecutive-days")
    public Result<Long> getConsecutiveDays(@RequestAttribute("userId") Long userId){
        Long consecutiveDays = checkinRecordsService.getConsecutiveDays(userId);
        return Result.success(consecutiveDays);
    }

    @GetMapping("/total-learned")
    public Result<Long> getTotalLearnedWords(@RequestAttribute("userId") Long userId){
        Long totalLearned = progressService.getTotalLearnedWords(userId);
        return Result.success(totalLearned);
    }

    @PostMapping("/cache/flush-word-library")
    public Result flushWordLibraryCache(@RequestAttribute("userId") Long userId) {
        log.info("用户 {} 触发词库缓存清理", userId);
        wordCacheService.flushWordLibraryCache();
        return Result.success();
    }
}
