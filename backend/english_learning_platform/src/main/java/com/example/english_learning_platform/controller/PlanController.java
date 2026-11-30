package com.example.english_learning_platform.controller;

import com.example.english_learning_platform.Vo.WordCheckVo.PlanVo;
import com.example.english_learning_platform.dto.wordcheckDto.PlanDto;
import com.example.english_learning_platform.result.Result;
import com.example.english_learning_platform.service.PlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/words/plan")
public class PlanController {
    @Autowired
    private PlanService planService;

    @CacheEvict(
            cacheNames = "user:plan",
            key = "#userId + ':' + #planDto.typeId"
    )
    @PostMapping()
    public Result<PlanVo> plan(@RequestAttribute("userId") Long userId,
                               @RequestBody PlanDto planDto){
        try {
            PlanVo planVo = planService.plan(userId, planDto);
            return Result.success(planVo);
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @Cacheable(
            cacheNames = "user:plan",
            key = "#userId + ':' + #typeId"
    )
    @GetMapping("/detail")
    public Result<PlanVo> getPlanInfo(@RequestAttribute("userId") Long userId,
                                      @RequestParam Long typeId){
        PlanVo planVo = planService.getPlanInfo(userId,typeId);
        return Result.success(planVo);
    }

}
