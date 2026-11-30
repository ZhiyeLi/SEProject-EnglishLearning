package com.example.english_learning_platform.Vo;

import lombok.Data;

import java.time.LocalDate;

/**
 * 学习计划响应对象（GET/POST/PUT 统一返回形态）。
 * 字段与前端 planData.js 消费契约一致：id/date/title/description/category/priority/startTime/endTime/completed。
 */
@Data
public class StudyPlanVo {
    private Long id;
    /** 序列化为 yyyy-MM-dd */
    private LocalDate date;
    private String title;
    private String description;
    private String category;
    private String priority;
    private String startTime;
    private String endTime;
    private Boolean completed;
    /** 最近更新时间，ISO 格式 yyyy-MM-ddTHH:mm:ss，可直接被 new Date() 解析（Profile.vue 动态流消费 completedAt || updatedAt） */
    private String updatedAt;
}
