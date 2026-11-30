package com.example.english_learning_platform.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.SimpleCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.*;

import java.time.Duration;

@EnableCaching
@Configuration
@Slf4j
public class RedisConfig implements CachingConfigurer {
    private GenericJackson2JsonRedisSerializer jsonSerializer(){
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.EVERYTHING, JsonTypeInfo.As.WRAPPER_ARRAY);
        return new GenericJackson2JsonRedisSerializer(mapper);
    }

    private RedisCacheConfiguration baseConfig(){
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30))
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith((RedisSerializationContext.SerializationPair
                        .fromSerializer(jsonSerializer())));
    }

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory){
        RedisCacheConfiguration defaults = baseConfig();

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaults)
                // 1. 词库类型：4 行纯静态 → 永久（Duration.ZERO = 不过期），词库导入时主动清
                .withCacheConfiguration("words:types", defaults.entryTtl(Duration.ZERO))
                // 3. 已选词库：一人一条、极少变 → 30 分钟（写时失效，TTL 只兜底）
                .withCacheConfiguration("user:selected-type", defaults.entryTtl(Duration.ofMinutes(30)))
                // 4. 打卡计划：一人×词库一条 → 30 分钟
                .withCacheConfiguration("user:plan", defaults.entryTtl(Duration.ofMinutes(30)))
                // 5. 打卡进度：随写变化 → 5 分钟（写时失效 + 短 TTL 双保险）
                .withCacheConfiguration("user:progress", defaults.entryTtl(Duration.ofMinutes(5)))
                // 6. 统计三兄弟：对实时性敏感（刚打卡就想看到 streak+1）→ 1~2 分钟，
                //    且三个 TTL 刻意错开，避免同一时刻大批过期（缓存雪崩对策）
                .withCacheConfiguration("user:today-status", defaults.entryTtl(Duration.ofMinutes(1)))
                .withCacheConfiguration("user:statistics", defaults.entryTtl(Duration.ofSeconds(90)))
                .withCacheConfiguration("user:consecutive-days", defaults.entryTtl(Duration.ofMinutes(2)))
                .build();
    }

    @Bean
    public RedisTemplate<String,Object> redisTemplate(RedisConnectionFactory factory){
        RedisTemplate<String,Object> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(factory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(jsonSerializer());
        redisTemplate.setHashKeySerializer(new StringRedisSerializer());
        redisTemplate.setHashValueSerializer(jsonSerializer());
        return redisTemplate;
    }

    @Override
    public CacheErrorHandler errorHandler(){
        return new SimpleCacheErrorHandler(){
            @Override
            public void handleCacheGetError(RuntimeException exception,Cache cache,Object key){
                log.warn("Redis 读取失败，降级直查 DB。cache={}, key={}, err={}",
                        cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("Redis 写入失败，跳过缓存。cache={}, key={}, err={}",
                        cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Redis 失效失败，靠 TTL 兜底。cache={}, key={}, err={}",
                        cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("Redis 清空失败。cache={}, err={}", cache.getName(), exception.getMessage());
            }
        };
    }
}
