package com.example.english_learning_platform.dto.RedisDto;

import lombok.Data;

import java.util.List;

@Data
public class RedisWordDto {
    private Long wordId;
    private String word;
    private Long typeId;
    private String imageUrl;
    private List<RedisWordSenseDto> senses;
}
