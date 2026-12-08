package com.gallop.fastddd.web.config;

import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.providers.SpringWebProvider;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 给 knife4j 页面组装 swagger-config 的对象：和 springdoc 自己的 {@code SwaggerWelcomeWebMvc} 用的是同一套算法
 * （都继承 {@link SwaggerWelcomeCommon}），但不是控制器，不会把 swagger-ui 的入口地址带回来。
 *
 * <p>{@link #buildUrlWithContextPath} 照搬 {@code SwaggerWelcomeWebMvc} 的同名方法：应用给接口文档配了前缀时，
 * 地址前面带上这个前缀（context path 和 servlet path 由 {@link SwaggerWelcomeCommon} 从当前请求里取）。
 * springdoc 升级后如果改了那边的方法，要跟着改。不直接用 {@code SwaggerWelcomeWebMvc} 是因为它带着
 * swagger-ui 入口地址的映射；这个类里也不能加控制器注解和映射注解。
 *
 * @author gallop
 * @since 2026-12-06
 */
final class Knife4jSwaggerWelcome extends SwaggerWelcomeCommon {

    private final ObjectProvider<SpringWebProvider> springWebProvider;

    Knife4jSwaggerWelcome(SwaggerUiConfigProperties swaggerUiConfigProperties,
                          SpringDocConfigProperties springDocConfigProperties,
                          ObjectProvider<SpringWebProvider> springWebProvider) {
        super(swaggerUiConfigProperties, springDocConfigProperties);
        this.springWebProvider = springWebProvider;
    }

    @Override
    protected String buildUrlWithContextPath(SwaggerUiConfigParameters swaggerUiConfigParameters, String url) {
        if (swaggerUiConfigParameters.getPathPrefix() == null) {
            swaggerUiConfigParameters.setPathPrefix(
                    springWebProvider.getObject().findPathPrefix(springDocConfigProperties));
        }
        String pathPrefix = swaggerUiConfigParameters.getPathPrefix();
        return url.startsWith(pathPrefix)
                ? buildUrl(swaggerUiConfigParameters.getContextPath(), url)
                : buildUrl(swaggerUiConfigParameters.getContextPath(), pathPrefix + url);
    }
}
