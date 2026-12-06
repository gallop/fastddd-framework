package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * knife4j 页面的配置：注册 {@code /doc.html} 和 {@code /webjars/**} 的静态资源映射，并把 {@link Knife4jProperties}
 * 暴露成 {@link Knife4jEnhanceConfiguration} 供应用读取。
 *
 * <p>增强功能（界面设置、生产屏蔽、Basic 认证）由 knife4j 的自动配置提供，开关是 {@code knife4j.enable}。
 * 框架在启动时把 {@code fastddd.web.knife4j.*} 折算过去（规则见 {@link Knife4jProperties}），这里不用再做什么。
 *
 * <p>这个配置类在 {@code com.gallop.fastddd.web} 包下，由框架的组件扫描注册，条件只看类路径上有没有 knife4j
 * 和 {@code fastddd.web.knife4j.enabled}，不依赖和其他自动配置的先后顺序。
 *
 * @author gallop
 * @since 2025-01-15
 */
@Configuration
@EnableKnife4j
@ConditionalOnClass(name = "com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j")
@ConditionalOnProperty(name = "fastddd.web.knife4j.enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(Knife4jProperties.class)
public class Knife4jConfiguration implements WebMvcConfigurer {

    private final Knife4jProperties properties;

    public Knife4jConfiguration(Knife4jProperties properties) {
        this.properties = properties;
    }

    /**
     * 配置静态资源处理
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (properties.isEnabled()) {
            registry.addResourceHandler("/doc.html**")
                    .addResourceLocations("classpath:/META-INF/resources/");
            registry.addResourceHandler("/webjars/**")
                    .addResourceLocations("classpath:/META-INF/resources/webjars/");
        }
    }

    /**
     * Knife4j增强配置Bean
     */
    @Bean
    public Knife4jEnhanceConfiguration knife4jEnhanceConfiguration() {
        return new Knife4jEnhanceConfiguration(properties);
    }

    /**
     * Knife4j增强配置内部类
     */
    public static class Knife4jEnhanceConfiguration {
        private final Knife4jProperties properties;

        public Knife4jEnhanceConfiguration(Knife4jProperties properties) {
            this.properties = properties;
        }

        /**
         * 获取基础配置
         */
        public Knife4jProperties getProperties() {
            return properties;
        }

        /**
         * 是否启用增强功能
         */
        public boolean isEnhanceEnabled() {
            return properties.isEnhance();
        }

        /**
         * 是否启用生产环境屏蔽
         */
        public boolean isProductionEnabled() {
            return properties.isProduction();
        }

        /**
         * 获取基础认证配置
         */
        public Knife4jProperties.Basic getBasicAuth() {
            return properties.getBasic();
        }
    }
}