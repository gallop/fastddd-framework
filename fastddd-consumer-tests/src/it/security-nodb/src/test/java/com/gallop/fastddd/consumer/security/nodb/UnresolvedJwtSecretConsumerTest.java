package com.gallop.fastddd.consumer.security.nodb;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.StandardEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 配置写 {@code secret: ${JWT_SECRET}} 而环境变量没有设置时（issue #9）。
 *
 * <p>Spring Boot 不报「找不到变量」，而是把占位符原样绑定成密钥。候选制品必须在启动时拒绝启动，
 * 并指出变量没有设置——不能报成「至少 64 字节」，让人去检查密钥长度。
 *
 * <p>单独用一个 {@link SpringApplicationBuilder} 启动：命令行参数的优先级高于场景自带的 application.yml。
 */
class UnresolvedJwtSecretConsumerTest {

    private static final String VARIABLE = "FASTDDD_CONSUMER_UNSET_JWT_SECRET";

    @Test
    void unsetPlaceholderFailsStartupAndNamesTheMissingVariable() {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(SecurityNoDatabaseConsumerTest.App.class)
                // 开发机上可能导出过环境变量；这里把系统环境变量拿掉，保证占位符解析不到
                .initializers(context -> context.getEnvironment().getPropertySources()
                        .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME));

        Throwable failure = null;
        try (ConfigurableApplicationContext ignored = builder.run(
                "--fastddd.security.jwt.secret=${" + VARIABLE + "}", "--server.port=0")) {
            // 走到这里说明没有拒绝不安全的密钥；try-with-resources 负责关掉启动出来的上下文
        } catch (RuntimeException | Error ex) {
            failure = ex;
        }

        assertThat(failure).as("占位符没有解析时必须拒绝启动").isNotNull();
        Throwable root = failure;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        assertThat(root.getMessage())
                .contains(VARIABLE)
                .contains("not set")
                .doesNotContain("64");
    }
}
