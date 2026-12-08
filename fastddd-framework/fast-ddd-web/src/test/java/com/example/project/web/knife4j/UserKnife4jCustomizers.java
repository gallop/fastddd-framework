package com.example.project.web.knife4j;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jSetting;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import io.swagger.v3.oas.models.OpenAPI;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.PriorityOrdered;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * 模拟应用自己声明 {@code Knife4jOpenApiCustomizer} Bean 的三种写法，只由 knife4j 相关测试显式引入。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的类（包括测试类里嵌套的配置类）都会被
 * {@code FastDddWebAutoConfiguration} 的组件扫描注册进每个测试的上下文。
 *
 * @author gallop
 * @since 2026-12-06
 */
public final class UserKnife4jCustomizers {

    private UserKnife4jCustomizers() {
    }

    /** 用应用自己 new 出来的配置对象构造。 */
    @TestConfiguration(proxyBeanMethods = false)
    public static class WithOwnProperties {

        @Bean
        Knife4jOpenApiCustomizer userKnife4jOpenApiCustomizer(SpringDocConfigProperties springDocConfigProperties) {
            Knife4jProperties properties = new Knife4jProperties();
            properties.setEnable(true);
            Knife4jSetting setting = new Knife4jSetting();
            setting.setFooterCustomContent("user-defined");
            properties.setSetting(setting);
            return new Knife4jOpenApiCustomizer(properties, springDocConfigProperties);
        }
    }

    /** 增强模式关着、用应用自己 new 出来的配置对象构造：knife4j 的原实现照样一调用就出错。 */
    @TestConfiguration(proxyBeanMethods = false)
    public static class DisabledWithOwnProperties {

        @Bean
        Knife4jOpenApiCustomizer userKnife4jOpenApiCustomizer(SpringDocConfigProperties springDocConfigProperties) {
            return new Knife4jOpenApiCustomizer(new Knife4jProperties(), springDocConfigProperties);
        }
    }

    /** 应用自己的配置类上写 {@code @EnableKnife4j}。 */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableKnife4j
    public static class EnabledByApplication {
    }

    /** 应用自己写的子类：不调用 {@code super.customise()}，本身就能在 springdoc 2.8 下运行。 */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Subclass {

        @Bean
        UserSubclassCustomizer userSubclassCustomizer(SpringDocConfigProperties springDocConfigProperties) {
            return new UserSubclassCustomizer(new Knife4jProperties(), springDocConfigProperties);
        }
    }

    /** 注入 knife4j 自动配置的属性对象来构造（增强模式开着时才有这个 Bean）。 */
    @TestConfiguration(proxyBeanMethods = false)
    public static class WithContextProperties {

        @Bean
        Knife4jOpenApiCustomizer userKnife4jOpenApiCustomizer(Knife4jProperties knife4jProperties,
                                                               SpringDocConfigProperties springDocConfigProperties) {
            return new Knife4jOpenApiCustomizer(knife4jProperties, springDocConfigProperties);
        }
    }

    /**
     * 模拟给 Bean 套代理的后处理器：给每个 customizer 套一层代理。
     *
     * <p>写得比 AOP 的自动代理创建器更「靠前」：那个创建器只实现 {@code Ordered}，这里实现
     * {@link PriorityOrdered}，Spring 先执行 {@code PriorityOrdered} 这一组。连它都要排在兼容层的后面，
     * 真正的 AOP 创建器自然更排在后面。
     */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Wrapping {

        @Bean
        static CustomizerProxyCreator customizerWrappingPostProcessor() {
            return new CustomizerProxyCreator();
        }
    }

    public static class CustomizerProxyCreator implements BeanPostProcessor, PriorityOrdered {

        @Override
        public int getOrder() {
            return PriorityOrdered.LOWEST_PRECEDENCE;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String beanName) {
            if (bean instanceof GlobalOpenApiCustomizer) {
                ProxyFactory proxyFactory = new ProxyFactory(bean);
                proxyFactory.setProxyTargetClass(true);
                return proxyFactory.getProxy();
            }
            return bean;
        }
    }

    public static class UserSubclassCustomizer extends Knife4jOpenApiCustomizer {

        public UserSubclassCustomizer(Knife4jProperties knife4jProperties, SpringDocConfigProperties springDocConfigProperties) {
            super(knife4jProperties, springDocConfigProperties);
        }

        @Override
        public void customise(OpenAPI openAPI) {
            openAPI.addExtension("x-user-subclass", true);
        }
    }
}
