package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link OpenApiConfiguration} 注册的三个接口文档分组的范围。
 *
 * @author gallop
 * @since 2026-12-05
 */
class OpenApiConfigurationGroupsTest {

    private final OpenApiConfiguration configuration = new OpenApiConfiguration(new OpenApiProperties());

    @Test
    void businessGroupShouldMatchTheApiPathsOfTheApplication() {
        assertThat(configuration.businessGroupedOpenApi().getPathsToMatch())
                .containsExactlyInAnyOrder("/business/**", "/app/**", "/api/**");
    }

    @Test
    void businessGroupShouldExcludeOnlyPackagesOfFrameworkModulesThatShipControllers() {
        // 只排除带控制器的框架模块包，不排除整个 com.gallop.fastddd：
        // 项目代码放在 com.gallop.fastddd.<项目名> 下时，自己的接口仍要出现在 business-api 里
        assertThat(configuration.businessGroupedOpenApi().getPackagesToExclude())
                .containsExactlyInAnyOrder(
                        "com.gallop.fastddd.web",
                        "com.gallop.fastddd.security",
                        "com.gallop.fastddd.identity");
    }

    @Test
    void frameworkGroupsShouldKeepScanningTheWholeFrameworkPackage() {
        assertThat(configuration.fastDddGroupedOpenApi().getPathsToMatch()).containsExactly("/api/**");
        assertThat(configuration.fastDddGroupedOpenApi().getPackagesToScan()).containsExactly("com.gallop.fastddd");

        assertThat(configuration.defaultGroupedOpenApi().getPathsToMatch()).containsExactly("/**");
        assertThat(configuration.defaultGroupedOpenApi().getPackagesToScan()).containsExactly("com.gallop.fastddd");
    }
}
