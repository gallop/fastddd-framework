package com.gallop.fastddd.web.config;

import com.example.project.web.springdoc.SpringDocPropertiesConfiguration;
import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.junit.jupiter.api.Test;
import org.springdoc.webmvc.ui.SwaggerConfigResource;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Knife4jSwaggerConfigConfiguration} 的装配条件：只有在 Servlet 应用里、swagger-ui 关着、接口文档和
 * knife4j 页面都开着、文档不在管理端口上、类路径上有 knife4j 时才注册。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jSwaggerConfigConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withUserConfiguration(SpringDocPropertiesConfiguration.class, Knife4jSwaggerConfigConfiguration.class);

    @Test
    void shouldRegisterTheConfigResourceWhenSwaggerUiIsOff() {
        runner.withPropertyValues("springdoc.swagger-ui.enabled=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasBean("knife4jSwaggerConfigResource");
            assertThat(context).hasSingleBean(SwaggerConfigResource.class);
        });
    }

    @Test
    void shouldRegisterNothingWhileSpringdocServesTheConfigResourceItself() {
        runner.run(context -> assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource"));
    }

    @Test
    void shouldRegisterNothingWhenTheDocumentsAreOff() {
        runner.withPropertyValues("springdoc.swagger-ui.enabled=false", "springdoc.api-docs.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource"));
    }

    @Test
    void shouldRegisterNothingWhenTheKnife4jPageIsOff() {
        runner.withPropertyValues("springdoc.swagger-ui.enabled=false", "fastddd.web.knife4j.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource"));
    }

    @Test
    void shouldRegisterNothingWhenTheDocumentsLiveOnTheManagementPort() {
        runner.withPropertyValues("springdoc.swagger-ui.enabled=false", "springdoc.use-management-port=true")
                .run(context -> assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource"));
    }

    @Test
    void shouldRegisterNothingWithoutKnife4j() {
        runner.withClassLoader(new FilteredClassLoader(EnableKnife4j.class))
                .withPropertyValues("springdoc.swagger-ui.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource"));
    }

    @Test
    void shouldRegisterNothingOutsideAWebApplication() {
        new ApplicationContextRunner()
                .withUserConfiguration(SpringDocPropertiesConfiguration.class, Knife4jSwaggerConfigConfiguration.class)
                .withPropertyValues("springdoc.swagger-ui.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean("knife4jSwaggerConfigResource");
                });
    }
}
