package com.gallop.fastddd.web.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.util.HashMap;
import java.util.List;

/**
 * 在应用配置加载完之后，把接口文档和 knife4j 的开关折算好装进环境
 * （{@link ApiDocsSwitches} 里有规则）。
 *
 * <p>knife4j 和 springdoc 的条件装配读的是原生属性（{@code knife4j.enable}、{@code springdoc.api-docs.enabled}
 * 这些），框架自己的开关要在这里换成它们，它们的条件才会跟着变。所以这一步要在环境准备阶段做，
 * 排在所有加载配置的处理器之后（{@link Ordered#LOWEST_PRECEDENCE}）。
 *
 * <p>配置有矛盾时抛 {@link IllegalStateException}，应用不启动，提示里一次列出全部问题。
 *
 * <p>只能看到这一刻已经在环境里的配置。配置文件、环境变量、命令行、Spring Boot 的测试属性都在这之前就位；
 * {@code @PropertySource} 和 {@code @DynamicPropertySource} 是之后才加进环境的，这里看不到，
 * 这几个开关不要写在它们里面。
 *
 * <p>注册在 {@code META-INF/spring.factories} 里。
 *
 * @author gallop
 * @since 2026-12-06
 */
public class ApiDocsSwitchEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String HEADER = "FastDDD 的接口文档配置有矛盾，应用没有启动。一共 %d 处：";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        ClassLoader classLoader = application != null ? application.getClassLoader() : null;
        ApiDocsSwitches switches = ApiDocsSwitches.resolve(environment, classLoader);
        if (!switches.problems().isEmpty()) {
            throw new IllegalStateException(message(switches.problems()));
        }
        MutablePropertySources sources = environment.getPropertySources();
        if (!switches.enforced().isEmpty()) {
            sources.addFirst(new MapPropertySource(ApiDocsSwitches.ENFORCED_PROPERTY_SOURCE,
                    new HashMap<String, Object>(switches.enforced())));
        }
        if (!switches.derived().isEmpty()) {
            sources.addLast(new MapPropertySource(ApiDocsSwitches.DERIVED_PROPERTY_SOURCE,
                    new HashMap<String, Object>(switches.derived())));
        }
    }

    private static String message(List<String> problems) {
        StringBuilder message = new StringBuilder(String.format(HEADER, problems.size()));
        for (int i = 0; i < problems.size(); i++) {
            message.append(System.lineSeparator()).append(i + 1).append(". ").append(problems.get(i));
        }
        return message.toString();
    }
}
