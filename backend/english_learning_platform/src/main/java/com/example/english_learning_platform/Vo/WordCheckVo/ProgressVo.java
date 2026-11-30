package com.example.english_learning_platform.Vo.WordCheckVo;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/words/progress 响应（接口文档 §7.1）。
 * 契约形状（以 typeId 字符串为键平铺 + 两个汇总字段）：
 * { "1": {"passedCount":3}, "2": {"passedCount":5}, "totalPassed": 8, "totalPractice": 120 }
 * 实现：内部 Map 经 @JsonAnyGetter 平铺序列化（字段已屏蔽 getter，不会出现名为 types 的键）。
 * 用法：ProgressVo vo = new ProgressVo(); vo.put("1", new TypeProgressVo(3L)); vo.setTotalPractice(120L);
 */
@Data
@NoArgsConstructor
public class ProgressVo {
    /** 全部词库 passed 词数（无前端消费者，可省略） */
    private Long totalPassed;
    /** 该用户全部进度行 SUM(practice_count)，供“每练习 100 词休息提醒”恢复累计数 */
    private Long totalPractice;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private final Map<String, TypeProgressVo> types = new LinkedHashMap<>();

    @JsonAnyGetter
    public Map<String, TypeProgressVo> any() {
        return types;
    }

    @JsonAnySetter
    public void put(String typeIdKey, TypeProgressVo value) {
        types.put(typeIdKey, value);
    }
}
