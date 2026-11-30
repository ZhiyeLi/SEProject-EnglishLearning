package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.Data;

@Data
public class WordProgressRow {
    private Long wordId;
    private Boolean starred;
    private Long reviewCount;
    private Long practiceCount;
}
