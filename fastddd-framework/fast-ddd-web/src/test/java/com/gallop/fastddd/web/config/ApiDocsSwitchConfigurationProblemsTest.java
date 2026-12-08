package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 配置里的矛盾在开关装进环境之后才检查得出来（{@code @PropertySource}、Spring Cloud 的 bootstrap 都会在那之后往
 * 环境里加配置源）。这时应用已经启动，不能再让它失败，但也不能不说：矛盾写进启动日志。
 *
 * @author gallop
 * @since 2026-12-07
 */
@ExtendWith(OutputCaptureExtension.class)
class ApiDocsSwitchConfigurationProblemsTest {

    @Test
    void problemsFoundOnlyAfterTheSwitchesWereInstalledShouldReachTheLog(CapturedOutput output) {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("fastddd.web.knife4j.enhance", "false");
        ((ConfigurableEnvironment) env).getPropertySources().addFirst(new MapPropertySource(
                "addedAfterTheSwitchesWereInstalled", Map.of("fastddd.web.knife4j.production", "true")));

        new ApiDocsSwitchConfiguration().closedApiDocsEntries(env, new WebProperties(), new DefaultResourceLoader());

        assertThat(output.getAll())
                .contains("接口文档配置有矛盾")
                .contains("fastddd.web.knife4j.enhance")
                .contains("fastddd.web.knife4j.production");
    }
}
