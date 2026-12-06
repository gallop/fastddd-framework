package com.example.project.web.knife4j;

import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 让测试上下文看不到 knife4j 的类，相当于使用方在依赖里把它排除了。由用到它的测试显式引入。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类都会被 {@code FastDddWebAutoConfiguration}
 * 的组件扫描注册进每个测试的上下文。
 *
 * @author gallop
 * @since 2026-12-06
 */
@Configuration(proxyBeanMethods = false)
public class Knife4jHiddenConfiguration {

    @Bean
    static FilteredClassLoader knife4jHidden() {
        return new FilteredClassLoader("com.github.xiaoymin.knife4j");
    }
}
