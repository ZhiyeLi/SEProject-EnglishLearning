package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.Data;

import java.util.List;

/**
 * 已打卡单词分页响应（GET /api/words/passed/page）。
 * list 为当前页单词的义项级扁平行（WordVo，多义项多行，前端按 wordId 去重）；
 * total 为词级总数（每词一行，与旧 /passed 去重后的数量一致）。
 */
@Data
public class WordPageVo {
    private List<WordVo> list;
    private long total;
    private int page;
    private int pageSize;
    private int totalPages;
}
