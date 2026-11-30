package com.example.english_learning_platform.service;

import com.example.english_learning_platform.Vo.WordCheckVo.ProgressVo;

public interface ProgressService {
    ProgressVo getProgressInfo(Long userId);

    /** 累计学词数（接口文档 §7.5）：passed_at 非 NULL 的拼写级去重词数，裸数字响应。 */
    Long getTotalLearnedWords(Long userId);
}
