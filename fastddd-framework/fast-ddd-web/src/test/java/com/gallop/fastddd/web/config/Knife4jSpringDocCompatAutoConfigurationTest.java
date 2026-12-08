package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 兼容层的装配条件：类路径上有 knife4j、并且没有显式关掉时才注册后处理器。
 *
 * <p>这个配置类在 {@code com.gallop.fastddd.web} 包下，会被框架的组件扫描直接注册，
 * 所以 {@code spring.autoconfigure.exclude} 对它不起作用，关掉它只能靠 {@code fastddd.web.knife4j.compatibility-layer}。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jSpringDocCompatAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Knife4jSpringDocCompatAutoConfiguration.class));

    @Test
    void shouldRegisterThePostProcessorWhenKnife4jIsOnTheClasspath() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(Knife4jOpenApiCustomizerCompatPostProcessor.class);
            assertThat(context).doesNotHaveBean(Knife4jOpenApiCustomizerCompat.class);
        });
    }

    @Test
    void shouldRegisterNothingWithoutKnife4j() {
        runner.withClassLoader(new FilteredClassLoader(Knife4jOpenApiCustomizer.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(Knife4jOpenApiCustomizerCompatPostProcessor.class);
                });
    }

    @Test
    void shouldRegisterNothingWhenTheCompatibilityLayerIsSwitchedOff() {
        runner.withPropertyValues("fastddd.web.knife4j.compatibility-layer=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(Knife4jOpenApiCustomizerCompatPostProcessor.class);
                });
    }
}
