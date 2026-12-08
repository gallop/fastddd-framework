package com.gallop.fastddd.web.config;

import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.providers.SpringWebProvider;
import org.springdoc.webmvc.ui.SwaggerConfigResource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * 关掉 swagger-ui 页面、只留 knife4j 页面时，补上 knife4j 页面要用的 {@code /v3/api-docs/swagger-config}。
 *
 * <p>springdoc 的整个 swagger-ui 配置（连同 {@code /v3/api-docs/swagger-config}，以及 swagger-ui 的属性 Bean）都以
 * {@code springdoc.swagger-ui.enabled} 为条件。knife4j 的页面却靠这个地址取分组列表，没有它页面一打开就报
 * 「Knife4j文档请求异常」。所以关掉 swagger-ui 时，只要 knife4j 页面和接口文档还开着，就由这里用 springdoc
 * 自己的 {@link SwaggerConfigResource} 把这个地址补回来；它只管这一个地址，swagger-ui 的页面和静态资源
 * 不会回来。
 *
 * <p>两份属性对象的取法不一样，都不能换成另一种。{@link SpringDocConfigProperties} 要用容器里的那个 Bean：
 * springdoc 把各个分组（{@code GroupedOpenApi} Bean）合并进了它，自己从环境里绑定一份的话分组列表是空的。
 * {@link SwaggerUiConfigProperties} 只能在这里绑定：它所在的配置类以 swagger-ui 开着为条件，这时容器里没有它；
 * 绑定出来的这份让 {@code springdoc.swagger-ui.*} 里进 swagger-config 的设置（排序方式等）照常生效。
 *
 * <p>文档放在管理端口上（{@code springdoc.use-management-port=true}）时这里不注册：那时 springdoc 走的是
 * 另一套入口，这里补上的地址会落在业务端口上。
 *
 * <p>这个配置类在 {@code com.gallop.fastddd.web} 包下，由框架的组件扫描注册，条件都只看配置项，
 * 不依赖和其他自动配置的先后顺序。方法上重复写的 {@code @ConditionalOnProperty} 是「并且」的关系，
 * Spring Boot 3.5 起才支持。
 *
 * @author gallop
 * @since 2026-12-06
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = {"com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j",
        "org.springdoc.webmvc.ui.SwaggerConfigResource"})
public class Knife4jSwaggerConfigConfiguration {

    @Bean
    @ConditionalOnProperty(name = "springdoc.swagger-ui.enabled", havingValue = "false")
    @ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnProperty(name = "fastddd.web.knife4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnProperty(name = "springdoc.use-management-port", havingValue = "false", matchIfMissing = true)
    public SwaggerConfigResource knife4jSwaggerConfigResource(Environment environment,
                                                              SpringDocConfigProperties springDocConfigProperties,
                                                              ObjectProvider<SpringWebProvider> springWebProvider) {
        SwaggerUiConfigProperties swaggerUiConfigProperties = Binder.get(environment)
                .bindOrCreate("springdoc.swagger-ui", SwaggerUiConfigProperties.class);
        return new SwaggerConfigResource(new Knife4jSwaggerWelcome(
                swaggerUiConfigProperties, springDocConfigProperties, springWebProvider));
    }
}
