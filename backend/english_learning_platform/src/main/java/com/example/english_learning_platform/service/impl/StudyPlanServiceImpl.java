package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.Vo.PlanStatisticsVo;
import com.example.english_learning_platform.Vo.StudyPlanVo;
import com.example.english_learning_platform.dto.studyPlanDto.StudyPlanDto;
import com.example.english_learning_platform.entity.StudyPlan;
import com.example.english_learning_platform.mapper.StudyPlanMapper;
import com.example.english_learning_platform.service.StudyPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习计划服务实现。业务异常统一抛 IllegalArgumentException，
 * 由 controller 转 Result.error 可读中文 message（与打卡模块一致）。
 */
@Service
public class StudyPlanServiceImpl implements StudyPlanService {

    private static final int TITLE_MAX_LEN = 255;
    private static final int DESC_MAX_LEN = 500;

    @Autowired
    private StudyPlanMapper studyPlanMapper;

    @Override
    public List<StudyPlanVo> getAllPlans(Long userId) {
        return studyPlanMapper.findAllByUser(userId);
    }

    @Override
    public List<StudyPlanVo> getPlansByDate(Long userId, String date) {
        return studyPlanMapper.findByUserAndDate(userId, parseDate(date));
    }

    @Override
    public List<StudyPlanVo> getTodayPlans(Long userId) {
        return studyPlanMapper.findByUserAndDate(userId, LocalDate.now());
    }

    @Override
    public Map<String, Object> getFirstPlanDate(Long userId) {
        LocalDate firstDate = studyPlanMapper.findFirstDate(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("firstDate", firstDate);
        return result;
    }

    @Override
    public PlanStatisticsVo getStatistics(Long userId) {
        List<StudyPlanVo> all = studyPlanMapper.findAllByUser(userId);

        PlanStatisticsVo statistics = new PlanStatisticsVo();
        statistics.setTotalPlans(all.size());

        long completed = all.stream().filter(p -> Boolean.TRUE.equals(p.getCompleted())).count();
        statistics.setCompletedPlans(completed);
        statistics.setCompletionRate(all.isEmpty() ? 0.0
                : Math.round(completed * 1000.0 / all.size()) / 10.0);

        Map<String, PlanStatisticsVo.CategoryStatVo> categoryStats = new HashMap<>();
        for (StudyPlanVo plan : all) {
            String category = plan.getCategory() == null || plan.getCategory().isBlank()
                    ? "其他" : plan.getCategory();
            PlanStatisticsVo.CategoryStatVo stat =
                    categoryStats.computeIfAbsent(category, k -> new PlanStatisticsVo.CategoryStatVo());
            stat.setTotal(stat.getTotal() + 1);
            if (Boolean.TRUE.equals(plan.getCompleted())) {
                stat.setCompleted(stat.getCompleted() + 1);
            }
        }
        statistics.setCategoryStats(categoryStats);
        return statistics;
    }

    @Override
    @Transactional
    public StudyPlanVo createPlan(Long userId, StudyPlanDto dto) {
        if (dto == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        if (dto.getDate() == null || dto.getDate().isBlank()) {
            throw new IllegalArgumentException("计划日期不能为空");
        }
        if (dto.getTitle() == null || dto.getTitle().isBlank()) {
            throw new IllegalArgumentException("计划标题不能为空");
        }
        if (dto.getTitle().length() > TITLE_MAX_LEN) {
            throw new IllegalArgumentException("计划标题不能超过" + TITLE_MAX_LEN + "字");
        }
        if (dto.getDescription() != null && dto.getDescription().length() > DESC_MAX_LEN) {
            throw new IllegalArgumentException("计划描述不能超过" + DESC_MAX_LEN + "字");
        }

        StudyPlan plan = new StudyPlan();
        plan.setUserId(userId);
        plan.setDate(parseDate(dto.getDate()));
        plan.setTitle(dto.getTitle().trim());
        plan.setDescription(dto.getDescription());
        plan.setCategory(defaultIfBlank(dto.getCategory(), "其他"));
        plan.setPriority(defaultIfBlank(dto.getPriority(), "medium"));
        plan.setStartTime(dto.getStartTime());
        plan.setEndTime(dto.getEndTime());
        plan.setCompleted(Boolean.TRUE.equals(dto.getCompleted()));

        studyPlanMapper.insert(plan);

        StudyPlanVo created = studyPlanMapper.findByIdAndUser(plan.getId(), userId);
        if (created == null) {
            throw new IllegalStateException("计划创建失败");
        }
        return created;
    }

    @Override
    @Transactional
    public StudyPlanVo updatePlan(Long userId, Long id, StudyPlanDto dto) {
        StudyPlanVo existing = requireOwned(userId, id);

        StudyPlan update = new StudyPlan();
        update.setId(id);
        update.setUserId(userId);
        if (dto != null) {
            if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
                if (dto.getTitle().trim().length() > TITLE_MAX_LEN) {
                    throw new IllegalArgumentException("计划标题不能超过" + TITLE_MAX_LEN + "字");
                }
                update.setTitle(dto.getTitle().trim());
            }
            if (dto.getDescription() != null) {
                if (dto.getDescription().length() > DESC_MAX_LEN) {
                    throw new IllegalArgumentException("计划描述不能超过" + DESC_MAX_LEN + "字");
                }
                update.setDescription(dto.getDescription());
            }
            if (StringUtils.hasText(dto.getCategory())) {
                update.setCategory(dto.getCategory());
            }
            if (StringUtils.hasText(dto.getPriority())) {
                update.setPriority(dto.getPriority());
            }
            update.setStartTime(dto.getStartTime());
            update.setEndTime(dto.getEndTime());
            update.setCompleted(dto.getCompleted());
            if (StringUtils.hasText(dto.getDate())) {
                update.setDate(parseDate(dto.getDate()));
            }
        }
        studyPlanMapper.update(update);

        return requireOwned(userId, id);
    }

    @Override
    @Transactional
    public StudyPlanVo toggleComplete(Long userId, Long id) {
        // 原子切换（SQL 层 1 - if_completed），避免读改写竞态
        int rows = studyPlanMapper.toggleCompleteByIdAndUser(id, userId);
        if (rows == 0) {
            throw new IllegalArgumentException("计划不存在");
        }
        return requireOwned(userId, id);
    }

    @Override
    @Transactional
    public int deletePlan(Long userId, Long id) {
        int rows = studyPlanMapper.deleteByIdAndUser(id, userId);
        if (rows == 0) {
            throw new IllegalArgumentException("计划不存在");
        }
        return rows;
    }

    @Override
    @Transactional
    public int batchDeletePlans(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请选择要删除的计划");
        }
        return studyPlanMapper.deleteBatch(userId, ids);
    }

    /** 校验计划存在且属于当前用户，否则抛业务异常 */
    private StudyPlanVo requireOwned(Long userId, Long id) {
        StudyPlanVo plan = studyPlanMapper.findByIdAndUser(id, userId);
        if (plan == null) {
            throw new IllegalArgumentException("计划不存在");
        }
        return plan;
    }

    /** 解析 yyyy-MM-dd，失败抛可读业务异常 */
    private LocalDate parseDate(String date) {
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("日期格式错误，应为 yyyy-MM-dd");
        }
    }

    private String defaultIfBlank(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
