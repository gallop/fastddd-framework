package com.gallop.fastddd.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * HTTP 安全属性（SEC-003：白名单最小化）。
 *
 * <p>SEC-003 步骤 2：通用默认白名单删除业务/开发专用路径——
 * H2 Console（仅开发期、生产暴露风险）、WebSocket（非通用）、
 * Studio 专属（/api/initializr、/api/ai-design/health）。
 * 框架认证端点（/auth/**、/actuator/health/**）与文档端点
 * （doc.html、webjars、swagger-ui、v3/api-docs）保留为通用默认。</p>
 *
 * <p>业务项目可通过 {@code fastddd.security.http.permit-all-paths} 覆盖白名单。注意是整体替换，不是追加：
 * 配置了这一项，上面的默认值全部失效，要用到的路径（包括接口文档相关的路径）都要自己列出来。</p>
 *
 * @author gallop
 * @since 1.0.0-jdk21
 */
@Data
@ConfigurationProperties(prefix = "fastddd.security.http")
public class SecurityHttpProperties {

    private List<String> permitAllPaths = new ArrayList<>(List.of(
            "/public/**",
            "/auth/**",
            "/api/auth/login",
            "/api/auth/code/send",
            "/api/auth/refresh",
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/swagger-resources/**",
            "/doc.html",
            // knife4j 的 doc.html 从 /webjars/** 加载 js、css；不放行时页面能打开但脚本 401，表现为白屏
            "/webjars/**",
            "/error"
    ));
}
