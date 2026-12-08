package com.example.project.web.docs;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * 模拟业务项目用函数式路由声明的一个接口：其中一条路由很宽泛，把接口文档的默认地址也盖住了。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类都会被 {@code FastDddWebAutoConfiguration}
 * 的组件扫描注册进每个测试的上下文。只由用到它的测试显式引入。
 *
 * @author gallop
 * @since 2026-12-06
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApplicationRoutesConfiguration {

    @Bean
    RouterFunction<ServerResponse> applicationRoutes() {
        return RouterFunctions.route()
                .GET("/v3/api-docs/**", request -> ServerResponse.ok().body("application route"))
                .GET("/application-route", request -> ServerResponse.ok().body("application route"))
                .build();
    }
}
