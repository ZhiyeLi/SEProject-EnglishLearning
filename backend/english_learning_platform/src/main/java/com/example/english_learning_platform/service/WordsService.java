package com.example.english_learning_platform.service;

import com.example.english_learning_platform.Vo.WordCheckVo.WordPageVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordVo;
import com.example.english_learning_platform.Vo.WordCheckVo.WordsTypeVo;
import com.example.english_learning_platform.dto.wordcheckDto.PlanDto;
import com.example.english_learning_platform.dto.wordcheckDto.PracticeDto;
import com.example.english_learning_platform.dto.wordcheckDto.ReviewDto;
import com.example.english_learning_platform.dto.wordcheckDto.UndoReviewDto;

import java.util.List;

public interface WordsService {
    List<WordsTypeVo> getTypes();

    Long selectedType(Long userId);

    void setSelectedType(Long typeId,Long userId);

    List<WordVo> getPassedWords(Long userId);

    /**
     * 记忆本分页查询（词级分页，PageHelper）。
     *
     * @param typeIds       词汇类型 id 列表，null/空 = 不筛
     * @param posCategories 词性类别名列表（名词/动词/…），null/空 = 不筛
     * @param starred       true=仅收藏 false=仅未收藏 null=不筛
     * @param reviewed      true=仅已复习 false=仅未复习 null=不筛
     */
    WordPageVo getPassedWordsPage(Long userId, int page, int pageSize,
                                  List<Long> typeIds, List<String> posCategories,
                                  Boolean starred, Boolean reviewed);

    List<WordVo> getUnpassedWords(Long userId, Long typeId);

    List<WordVo> getTodayPassedWords(Long userId, Long typeId);

    void markPassed(Long userId, Long typeId, Long wordId);

    void unmarkPassed(Long userId,Long typeId,Long wordId);

    void starWord(Long userId, Long typeId, Long wordId);

    void unstarWord(Long userId, Long wordId);

    void review(Long userId, ReviewDto reviewDto);

    void undoReview(Long userId, UndoReviewDto undoReviewDto);

    void practice(Long userId, PracticeDto practiceDto);
}
