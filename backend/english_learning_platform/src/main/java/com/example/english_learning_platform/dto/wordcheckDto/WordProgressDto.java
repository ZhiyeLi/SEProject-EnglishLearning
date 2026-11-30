package com.example.english_learning_platform.dto.wordcheckDto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class WordProgressDto {
    private Long userId;
    private Long wordId;
    private Long typeId;
    private LocalDateTime passedAt;
    private Long reviewCount;
    private LocalDateTime lastReviewedAt;
    private Long practiceCount;
    private LocalDateTime lastPracticedAt;
    private Integer starred;
    private LocalDateTime starredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
