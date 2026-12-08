package com.example.project.web.docs;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;

/**
 * 模拟业务项目自己注册的处理器映射（{@link SimpleUrlHandlerMapping}），接的是一个被关掉的入口下面的地址。
 * 一个没有设 order，一个设在框架的拦截前面。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类都会被 {@code FastDddWebAutoConfiguration}
 * 的组件扫描注册进每个测试的上下文。只由用到它的测试显式引入。
 *
 * @author gallop
 * @since 2026-12-07
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApplicationHandlerMappingsConfiguration {

    public static final String IN_DEFAULT_ORDER = "/v3/api-docs/own-default-order";
    public static final String IN_FRONT_OF_THE_FRAMEWORK = "/v3/api-docs/own-in-front";
    public static final String BODY = "application handler";

    @Bean
    SimpleUrlHandlerMapping theApplicationsMappingInDefaultOrder() {
        SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
        mapping.setUrlMap(Map.of(IN_DEFAULT_ORDER, new ApplicationOwnHandler()));
        return mapping;
    }

    @Bean
    SimpleUrlHandlerMapping theApplicationsMappingInFrontOfTheFramework() {
        SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
        mapping.setOrder(0);
        mapping.setUrlMap(Map.of(IN_FRONT_OF_THE_FRAMEWORK, new ApplicationOwnHandler()));
        return mapping;
    }

    static class ApplicationOwnHandler implements HttpRequestHandler {

        @Override
        public void handleRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
            response.setContentType("text/plain;charset=UTF-8");
            PrintWriter writer = response.getWriter();
            writer.write(BODY);
            writer.flush();
        }
    }
}
