package com.example.project.web.springdoc;

import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 只为装配测试提供 springdoc 的属性 Bean，由用到它的测试显式引入。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类（包括测试类里嵌套的）都会被
 * {@code FastDddWebAutoConfiguration} 的组件扫描注册进每个测试的上下文。
 *
 * @author gallop
 * @since 2026-12-06
 */
@Configuration(proxyBeanMethods = false)
public class SpringDocPropertiesConfiguration {

    @Bean
    SpringDocConfigProperties springDocConfigProperties() {
        return new SpringDocConfigProperties();
    }
}
