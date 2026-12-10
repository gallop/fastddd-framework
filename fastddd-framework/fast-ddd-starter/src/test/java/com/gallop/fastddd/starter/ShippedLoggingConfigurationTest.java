package com.gallop.fastddd.starter;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 框架的 jar 里不带 Spring Boot 会自动加载的 Logback 配置文件。
 *
 * <p>应用没有自己的日志配置文件时，Spring Boot 按固定文件名在 classpath 上查找，找到哪个就用哪个。
 * 库的 jar 里只要带上其中一个，应用加载到的就是库的配置：控制台格式和输出文件被库接管，
 * {@code logging.pattern.console}、{@code logging.file.name} 这些应用配置不再生效。
 *
 * @author gallop
 * @since 2026-12-10
 */
class ShippedLoggingConfigurationTest {

    /** Spring Boot 不用设置 {@code logging.config} 就会查找的文件名：标准名和对应的 {@code -spring} 名。 */
    private static final List<String> AUTO_LOADED = List.of(
            "logback-test.groovy", "logback-test-spring.groovy",
            "logback-test.xml", "logback-test-spring.xml",
            "logback.groovy", "logback-spring.groovy",
            "logback.xml", "logback-spring.xml");

    @Test
    void starterClasspathCarriesNoLoggingConfigurationThatSpringBootLoadsOnItsOwn() throws IOException {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        Map<String, List<URL>> found = new LinkedHashMap<>();
        for (String name : AUTO_LOADED) {
            List<URL> urls = Collections.list(loader.getResources(name));
            if (!urls.isEmpty()) {
                found.put(name, urls);
            }
        }

        assertThat(found)
                .as("框架的 jar 不能带 Spring Boot 会自动加载的 Logback 配置文件")
                .isEmpty();
    }
}
