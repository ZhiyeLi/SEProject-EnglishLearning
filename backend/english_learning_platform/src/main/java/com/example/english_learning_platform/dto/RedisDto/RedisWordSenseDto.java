package com.example.english_learning_platform.dto.RedisDto;

import lombok.Data;

@Data
public class RedisWordSenseDto {
    private Long senseId;
    private String partOfSpeech;
    private String phonetic;
    private String definition;
    private String example;
    private String audioUrl;
    private Integer sortOrder;
}
