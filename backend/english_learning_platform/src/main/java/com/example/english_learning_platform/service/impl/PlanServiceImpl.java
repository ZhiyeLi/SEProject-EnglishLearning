package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.Vo.WordCheckVo.PlanVo;
import com.example.english_learning_platform.constant.Default;
import com.example.english_learning_platform.dto.wordcheckDto.PlanDto;
import com.example.english_learning_platform.entity.wordCheck.CheckinPlans;
import com.example.english_learning_platform.mapper.PlanMapper;
import com.example.english_learning_platform.service.PlanService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@Slf4j
public class PlanServiceImpl implements PlanService {
    @Autowired
    private PlanMapper planMapper;

    @Override
    public PlanVo plan(Long userId, PlanDto planDto) {
        // §6.1 服务端校验：wordsPerDay 20~200、typeId 必须存在（失败抛业务异常，controller 转可读中文 message）
        if (planDto.getWordsPerDay() == null
                || planDto.getWordsPerDay() < 20
                || planDto.getWordsPerDay() > 200) {
            throw new IllegalArgumentException("每日打卡数量必须在20-200之间");
        }
        if (planDto.getTypeId() == null || planMapper.countType(planDto.getTypeId()) == 0) {
            throw new IllegalArgumentException("词汇类型不存在");
        }

        CheckinPlans checkinPlans = new CheckinPlans();
        BeanUtils.copyProperties(planDto, checkinPlans);
        checkinPlans.setUserId(userId);
        // 制订/修改即重置为当天、状态回 active（§6.1）
        checkinPlans.setStartDate(LocalDate.now());
        checkinPlans.setStatus(Default.STATUS_0);
        checkinPlans.setCreatedAt(LocalDateTime.now());
        checkinPlans.setUpdatedAt(LocalDateTime.now());
        // 按 (user_id,type_id) upsert（addPlan 的 ON DUPLICATE KEY UPDATE）
        planMapper.addPlan(checkinPlans);

        // 返回落库后的计划对象供前端直接缓存（§6.1：前端消费 wordsPerDay/typeId，不回读）
        return planMapper.getPlanInfo(userId, planDto.getTypeId());
    }

    @Override
    public PlanVo getPlanInfo(Long userId, Long typeId) {
        return planMapper.getPlanInfo(userId, typeId);
    }
}
