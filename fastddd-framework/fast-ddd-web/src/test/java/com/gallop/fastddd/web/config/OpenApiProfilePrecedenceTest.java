package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 内置的 {@code openapi} profile 和应用 jar 里的 {@code application.yml} 在同一个位置上（都在类路径的根下面）。
 * Spring Boot 的规则是同一位置上带 profile 的文件优先于不带的，所以 profile 里的值盖住应用 {@code application.yml}
 * 里的同名配置。这一点写进了参考文档，这里量一遍：哪天 Spring Boot 改了规则，文档要跟着改。
 *
 * <p>做法是把框架的 profile 文件原样拷到一个目录里，和应用的一份 {@code application.yml} 放在一起，再让
 * Spring Boot 只从那个目录读配置：两个文件的位置关系和应用 jar、框架 jar 在类路径上时一样。
 *
 * @author gallop
 * @since 2026-12-07
 */
class OpenApiProfilePrecedenceTest {

    @Configuration(proxyBeanMethods = false)
    static class EmptyConfiguration {
    }

    @TempDir
    Path applicationDirectory;

    @Test
    void theProfileShouldOverrideTheApplicationFileNextToIt() throws IOException {
        Files.writeString(applicationDirectory.resolve("application.yml"), """
                spring:
                  profiles:
                    include: openapi
                fastddd:
                  web:
                    knife4j:
                      enhance: false
                """, StandardCharsets.UTF_8);
        try (var profile = new ClassPathResource("application-openapi.yml").getInputStream()) {
            Files.copy(profile, applicationDirectory.resolve("application-openapi.yml"));
        }
        SpringApplication application = new SpringApplication(EmptyConfiguration.class);
        application.setDefaultProperties(Map.of(
                "spring.main.web-application-type", "none",
                "spring.main.banner-mode", "off",
                "spring.config.location", applicationDirectory.toUri().toString()));

        // profile 里的 enhance: true 胜出，和它自己的界面设置不冲突，应用能启动；应用的 false 胜出的话启动失败
        try (ConfigurableApplicationContext context = application.run()) {
            assertThat(context.getEnvironment().getProperty("fastddd.web.knife4j.enhance")).isEqualTo("true");
        }
    }
}
