package com.example.english_learning_platform.entity.wordCheck;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class WordSenses {
    private Long senseId;
    private Long wordId;
    private String partOfSpeech;
    private String phonetic;
    private String definition;
    private String definitionHash;
    private String example;
    private String synonyms;
    private String antonyms;
    private String usageNotes;
    private String audioUrl;
    private Long sortOrder;
}
