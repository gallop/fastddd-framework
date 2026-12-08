package com.gallop.fastddd.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code fastddd.security.http.permit-all-paths} 的绑定语义。
 *
 * <p>集成指南 3.2 节说明：配置了这一项就是整体替换默认白名单，不是追加。这里用 Spring Boot 的
 * Binder 实际绑定一次，锁定文档的这个前提——绑定语义变了，文档和示例就得跟着改。
 */
class SecurityHttpPropertiesBindingTest {

    @Test
    void configuredPermitAllPathsReplaceTheDefaultList() {
        Binder binder = new Binder(new MapConfigurationPropertySource(Map.of(
                "fastddd.security.http.permit-all-paths[0]", "/ws/**",
                "fastddd.security.http.permit-all-paths[1]", "/api/auth/login")));

        SecurityHttpProperties bound = binder
                .bindOrCreate("fastddd.security.http", SecurityHttpProperties.class);

        assertThat(bound.getPermitAllPaths())
                .as("配置了 permit-all-paths 时只剩配置里的路径，默认白名单不保留")
                .containsExactly("/ws/**", "/api/auth/login");
    }

    @Test
    void commaSeparatedPermitAllPathsAlsoReplaceTheDefaultList() {
        Binder binder = new Binder(new MapConfigurationPropertySource(Map.of(
                "fastddd.security.http.permit-all-paths", "/ws/**,/api/auth/login")));

        SecurityHttpProperties bound = binder
                .bindOrCreate("fastddd.security.http", SecurityHttpProperties.class);

        assertThat(bound.getPermitAllPaths())
                .as("逗号分隔的写法同样是整体替换")
                .containsExactly("/ws/**", "/api/auth/login");
    }

    @Test
    void unconfiguredPermitAllPathsKeepTheDefaultList() {
        SecurityHttpProperties bound = new Binder(new MapConfigurationPropertySource(Map.of()))
                .bindOrCreate("fastddd.security.http", SecurityHttpProperties.class);

        assertThat(bound.getPermitAllPaths())
                .isEqualTo(new SecurityHttpProperties().getPermitAllPaths());
    }
}
