package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.Data;

/**
 * 单词行统一形状（Word Row Contract，文档 4.1）。
 * passed/unpassed/today-words 返回的义项级扁平行。
 */
@Data
public class WordVo {
    private Long wordId;
    private String word;
    private Long typeId;
    private String partOfSpeech;
    private String definition;
    private String phonetic;
    private String example;
    private String imageUrl;
    private String audioUrl;
    private Boolean starred;
    private Long reviewCount;
    private Long practiceCount;
}
