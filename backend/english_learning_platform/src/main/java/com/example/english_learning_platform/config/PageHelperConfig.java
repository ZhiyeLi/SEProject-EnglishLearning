package com.example.english_learning_platform.config;

import com.github.pagehelper.PageInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

/**
 * PageHelper 分页插件注册。
 * mybatis-spring-boot-starter 会自动把容器中的 Interceptor Bean 装配进 SqlSessionFactory，
 * 因此只需声明 PageInterceptor 即可（无需 starter，避免其携带的 mybatis-spring-boot 2.x 传递依赖冲突）。
 */
@Configuration
public class PageHelperConfig {

    @Bean
    public PageInterceptor pageInterceptor() {
        PageInterceptor interceptor = new PageInterceptor();
        Properties properties = new Properties();
        properties.setProperty("helperDialect", "mysql");
        // 页码超出范围时回退到最后一页，避免翻页越界返回空页
        properties.setProperty("reasonable", "true");
        interceptor.setProperties(properties);
        return interceptor;
    }
}
