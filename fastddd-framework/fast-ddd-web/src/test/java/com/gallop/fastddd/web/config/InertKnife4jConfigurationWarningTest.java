package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.context.SpringBootTest;

import com.gallop.fastddd.web.TestApplication;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 4 的警告要真的出现在启动日志里：接口文档关着时，配置了却不起作用的 knife4j 配置各提示一次，写明是哪个 key。
 *
 * <p>开关是在环境准备阶段折算好装进环境的；等上下文启动、要决定关掉哪些入口时，环境里已经装着框架压上去的值
 * （{@code fastddd.web.knife4j.enhance = false}）。这时候再解析，看到的必须还是使用者写的那份配置，否则警告就没了。
 *
 * @author gallop
 * @since 2026-12-07
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "fastddd.web.knife4j.enhance=true",
        "fastddd.web.knife4j.production=true"})
class InertKnife4jConfigurationWarningTest {

    @Test
    void configurationThatDoesNotTakeEffectShouldBeWarnedAboutOnceEach(CapturedOutput output) {
        assertThat(output.getAll())
                .as("开着增强的开关被框架压掉了，警告里要写它")
                .containsOnlyOnce("接口文档配置需要留意：接口文档关着，knife4j 的增强功能没有启动"
                        + "（`fastddd.web.knife4j.enhance = true` 不起作用）：它依赖接口文档。")
                .as("其余不起作用的配置列在另一条里")
                .containsOnlyOnce("接口文档配置需要留意：接口文档关着，knife4j 的生产屏蔽、Basic 认证和界面设置不起作用"
                        + "（它们都依赖接口文档）：`fastddd.web.knife4j.production`。");
    }
}
