package com.gallop.fastddd.web.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * knife4j 兼容层：让 knife4j 的增强模式（{@code knife4j.enable=true}）能在 springdoc 2.8 下使用。
 *
 * <p>knife4j 4.5.0 的 {@code Knife4jOpenApiCustomizer} 在 springdoc 2.8 下只要运行就抛 {@code NoSuchMethodError}，
 * 所有文档地址都是 500。这里注册一个后处理器把它换成框架里的等价实现，见
 * {@link Knife4jOpenApiCustomizerCompatPostProcessor}。只有类路径上有 knife4j 时才生效；类路径上的 springdoc
 * 是 knife4j 能跑的版本时，后处理器什么都不替换。
 *
 * <p>用 {@code @ConditionalOnClass} 的类名形式：这个配置类在 {@code com.gallop.fastddd.web} 包下，会被框架的
 * 组件扫描直接注册，用类名判断才不会在 knife4j 不在时加载到它的类。也正因为是组件扫描注册的，
 * {@code spring.autoconfigure.exclude} 对它不起作用，要关掉兼容层用
 * {@code fastddd.web.knife4j.compatibility-layer=false}。
 *
 * @author gallop
 * @since 2026-12-06
 */
@AutoConfiguration
@ConditionalOnClass(name = "com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer")
@ConditionalOnProperty(name = "fastddd.web.knife4j.compatibility-layer", havingValue = "true", matchIfMissing = true)
public class Knife4jSpringDocCompatAutoConfiguration {

    /**
     * 必须是 static 方法：后处理器要在其他 Bean 创建之前注册好，不能等所在的配置类先被实例化。
     * 返回类型要写成具体的类，不能只写 {@code BeanPostProcessor}：Spring 按 Bean 的声明类型给后处理器分组，
     * 写成接口的话它会落到最后注册的那一组，排在给 Bean 套代理的后处理器之后。
     */
    @Bean
    public static Knife4jOpenApiCustomizerCompatPostProcessor knife4jOpenApiCustomizerCompatPostProcessor() {
        return new Knife4jOpenApiCustomizerCompatPostProcessor();
    }
}
