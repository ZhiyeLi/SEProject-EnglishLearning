package com.example.english_learning_platform.controller;

import com.example.english_learning_platform.Vo.PlanStatisticsVo;
import com.example.english_learning_platform.Vo.StudyPlanVo;
import com.example.english_learning_platform.dto.studyPlanDto.BatchDeletePlansDto;
import com.example.english_learning_platform.dto.studyPlanDto.StudyPlanDto;
import com.example.english_learning_platform.result.Result;
import com.example.english_learning_platform.service.StudyPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 学习计划接口（时间表模块），对应前端 src/api/plan.js 的 /api/plans 契约：
 * GET /api/plans                    全部计划
 * GET /api/plans/today              今日计划
 * GET /api/plans/{date}             指定日期计划（yyyy-MM-dd）
 * GET /api/plans/first-plan-date    最早计划日期
 * GET /api/plans/statistics         计划统计
 * POST /api/plans                   创建计划
 * PUT /api/plans/{id}               更新计划
 * PUT /api/plans/{id}/complete      切换完成状态
 * DELETE /api/plans/{id}            删除计划
 * DELETE /api/plans/batch           批量删除计划
 */
@RestController
@RequestMapping("/api/plans")
public class StudyPlanController {

    @Autowired
    private StudyPlanService studyPlanService;

    @GetMapping
    public Result<List<StudyPlanVo>> getAllPlans(@RequestAttribute("userId") Long userId) {
        try {
            return Result.success(studyPlanService.getAllPlans(userId));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/today")
    public Result<List<StudyPlanVo>> getTodayPlans(@RequestAttribute("userId") Long userId) {
        try {
            return Result.success(studyPlanService.getTodayPlans(userId));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/{date}")
    public Result<List<StudyPlanVo>> getPlansByDate(@RequestAttribute("userId") Long userId,
                                                    @PathVariable String date) {
        try {
            return Result.success(studyPlanService.getPlansByDate(userId, date));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/first-plan-date")
    public Result<Map<String, Object>> getFirstPlanDate(@RequestAttribute("userId") Long userId) {
        try {
            return Result.success(studyPlanService.getFirstPlanDate(userId));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/statistics")
    public Result<PlanStatisticsVo> getStatistics(@RequestAttribute("userId") Long userId) {
        try {
            return Result.success(studyPlanService.getStatistics(userId));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping
    public Result<StudyPlanVo> createPlan(@RequestAttribute("userId") Long userId,
                                          @RequestBody StudyPlanDto dto) {
        try {
            return Result.success(studyPlanService.createPlan(userId, dto));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public Result<StudyPlanVo> updatePlan(@RequestAttribute("userId") Long userId,
                                          @PathVariable Long id,
                                          @RequestBody StudyPlanDto dto) {
        try {
            return Result.success(studyPlanService.updatePlan(userId, id, dto));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}/complete")
    public Result<StudyPlanVo> toggleComplete(@RequestAttribute("userId") Long userId,
                                              @PathVariable Long id) {
        try {
            return Result.success(studyPlanService.toggleComplete(userId, id));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public Result<Integer> deletePlan(@RequestAttribute("userId") Long userId,
                                      @PathVariable Long id) {
        try {
            return Result.success(studyPlanService.deletePlan(userId, id));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/batch")
    public Result<Integer> batchDeletePlans(@RequestAttribute("userId") Long userId,
                                            @RequestBody BatchDeletePlansDto dto) {
        try {
            return Result.success(studyPlanService.batchDeletePlans(userId,
                    dto == null ? null : dto.getIds()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }
}
