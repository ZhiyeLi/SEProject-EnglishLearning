package com.example.english_learning_platform.service;

import com.example.english_learning_platform.Vo.WordCheckVo.PlanVo;
import com.example.english_learning_platform.dto.wordcheckDto.PlanDto;

public interface PlanService {
    /** 制订/修改计划（upsert），返回落库后的计划对象供前端直接缓存。 */
    PlanVo plan(Long userId, PlanDto planDto);

    PlanVo getPlanInfo(Long userId, Long typeId);
}
