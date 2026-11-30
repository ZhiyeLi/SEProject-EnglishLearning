package com.example.english_learning_platform.service;

import com.example.english_learning_platform.dto.RedisDto.RedisWordDto;

import java.util.List;
import java.util.Map;

public interface WordCacheService {
    Map<Long, RedisWordDto> getWordDetailsByIds(List<Long> wordIds);

    void flushWordLibraryCache();
}
