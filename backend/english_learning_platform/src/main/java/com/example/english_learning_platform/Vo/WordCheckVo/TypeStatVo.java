package com.example.english_learning_platform.Vo.WordCheckVo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当日词库维度统计（接口文档 §7.2 typeStats 项）：以 typeId 字符串为键 →
 * { "1": { "learn": 3, "review": 2 }, ... }
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TypeStatVo {
    /** 词库ID（mapper 聚合行承接用，SQL 别名 type 映射；响应中冗余于 map 键，可 @JsonIgnore 收紧契约） */
    private String type;
    /** 当日该词库 learn 流水词数 */
    private Long learn;
    /** 当日该词库 review 流水词数 */
    private Long review;
}
