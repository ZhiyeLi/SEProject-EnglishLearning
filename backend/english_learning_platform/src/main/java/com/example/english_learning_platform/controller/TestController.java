package com.example.english_learning_platform.controller;

import com.example.english_learning_platform.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 测试控制器
 * 用于验证数据库连接和基本功能
 *
 * 【跨模块改动标记·单词打卡服务清除】
 * 原实现含 GET /api/test/word-types、GET /api/test/words、GET /api/test/words/type/{typeId}
 * 三个单词测试端点（依赖 WordRepository/WordTypeRepository/Word/WordType），
 * 以及 /stats 中的 wordCount/wordTypeCount 统计。单词打卡服务已整体移除，以上内容一并删除。
 */
@RestController
@RequestMapping("/api/test")
@CrossOrigin(origins = "*")
public class TestController {

    @Autowired
    private UserRepository userRepository;

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "UP");
        result.put("message", "MySQL 后端服务运行正常");
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    /**
     * 获取数据统计
     */
    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("userCount", userRepository.count());
        return stats;
    }
}
