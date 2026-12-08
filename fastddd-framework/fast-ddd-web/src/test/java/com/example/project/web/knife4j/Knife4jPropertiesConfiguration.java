package com.example.project.web.knife4j;

import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 让 knife4j 自己的配置类按它被自动装配时的样子绑定一遍（{@code @ConfigurationProperties(prefix = "knife4j")} 的一个 Bean），
 * 由用到它的测试显式引入。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类（包括测试类里嵌套的）都会被
 * {@code FastDddWebAutoConfiguration} 的组件扫描注册进每个测试的上下文。这里多出一个 knife4j 的属性 Bean，
 * knife4j 的自动装配就因为找到两个而不启动。
 *
 * @author gallop
 * @since 2026-12-08
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties
public class Knife4jPropertiesConfiguration {

    @Bean
    @ConfigurationProperties(prefix = "knife4j")
    Knife4jProperties knife4jProperties() {
        return new Knife4jProperties();
    }
}
