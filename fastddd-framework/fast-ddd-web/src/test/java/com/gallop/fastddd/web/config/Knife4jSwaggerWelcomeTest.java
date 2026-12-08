package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigParameters;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.providers.SpringWebProvider;
import org.springdoc.webmvc.core.providers.SpringWebMvcProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Knife4jSwaggerWelcome} 里照搬 springdoc 的那段地址组装：带上 context path 和前缀。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jSwaggerWelcomeTest {

    private static final String DOCUMENTS_MAPPING = "/v3/api-docs";

    @Test
    void theUrlShouldCarryTheContextPath() {
        SwaggerUiConfigParameters parameters = parametersWithPrefix("");
        parameters.setContextPath("/app");

        assertThat(welcomeWithoutMappings().buildUrlWithContextPath(parameters, "/v3/api-docs/default"))
                .isEqualTo("/app/v3/api-docs/default");
    }

    @Test
    void theConfiguredPathPrefixShouldBePutInFrontOfTheUrl() {
        SwaggerUiConfigParameters parameters = parametersWithPrefix("/api");
        parameters.setContextPath("/app");

        assertThat(welcomeWithoutMappings().buildUrlWithContextPath(parameters, "/v3/api-docs/default"))
                .isEqualTo("/app/api/v3/api-docs/default");
        assertThat(welcomeWithoutMappings().buildUrlWithContextPath(parameters, "/api/v3/api-docs/default"))
                .as("地址已经带着前缀时不再重复加")
                .isEqualTo("/app/api/v3/api-docs/default");
    }

    @Test
    void theWelcomeShouldNotBeAController() {
        assertThat(Knife4jSwaggerWelcome.class.isAnnotationPresent(Controller.class)).isFalse();
        assertThat(Knife4jSwaggerWelcome.class.getDeclaredMethods())
                .as("带上映射注解的方法会被注册成 swagger-ui 的入口；这里只能有组装地址的方法")
                .noneMatch(method -> AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class));
    }

    @Test
    void thePrefixInFrontOfTheDocumentsMappingShouldBeTakenFromTheHandlerMappings() throws Exception {
        Object controller = new Object() {
            @GetMapping("/api" + DOCUMENTS_MAPPING)
            public void documents() {
            }
        };
        RequestMappingHandlerMapping handlerMapping = new RequestMappingHandlerMapping();
        handlerMapping.registerMapping(RequestMappingInfo.paths("/api" + DOCUMENTS_MAPPING).build(), controller,
                controller.getClass().getMethod("documents"));
        SwaggerUiConfigParameters parameters = new SwaggerUiConfigParameters(new SwaggerUiConfigProperties());
        parameters.setContextPath("/app");

        assertThat(welcome(handlerMapping).buildUrlWithContextPath(parameters, "/v3/api-docs/default"))
                .as("springdoc 从接口文档地址的映射里量出前缀，这里要用同一个 provider")
                .isEqualTo("/app/api/v3/api-docs/default");
    }

    private static SwaggerUiConfigParameters parametersWithPrefix(String pathPrefix) {
        SwaggerUiConfigParameters parameters = new SwaggerUiConfigParameters(new SwaggerUiConfigProperties());
        parameters.setPathPrefix(pathPrefix);
        return parameters;
    }

    private static Knife4jSwaggerWelcome welcomeWithoutMappings() {
        return welcome(null);
    }

    /** 注册 springdoc 的 provider；{@code handlerMapping} 不为 null 时容器里就有一个接口文档地址的映射。 */
    private static Knife4jSwaggerWelcome welcome(RequestMappingHandlerMapping handlerMapping) {
        StaticWebApplicationContext context = new StaticWebApplicationContext();
        SpringWebMvcProvider provider = new SpringWebMvcProvider();
        provider.setApplicationContext(context);
        context.getBeanFactory().registerSingleton("springWebProvider", provider);
        if (handlerMapping != null) {
            context.getBeanFactory().registerSingleton("requestMappingHandlerMapping", handlerMapping);
        }
        ObjectProvider<SpringWebProvider> springWebProvider = context.getBeanProvider(SpringWebProvider.class);
        return new Knife4jSwaggerWelcome(new SwaggerUiConfigProperties(), new SpringDocConfigProperties(),
                springWebProvider);
    }
}
