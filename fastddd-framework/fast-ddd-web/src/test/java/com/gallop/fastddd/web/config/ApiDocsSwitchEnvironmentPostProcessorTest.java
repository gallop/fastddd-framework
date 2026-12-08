package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.Knife4jPropertiesConfiguration;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link ApiDocsSwitchEnvironmentPostProcessor}：解析结果装进环境，knife4j 和 springdoc 的条件装配看到的
 * 已经是折算后的值；配置有矛盾时应用不启动。
 *
 * @author gallop
 * @since 2026-12-06
 */
@ExtendWith(OutputCaptureExtension.class)
class ApiDocsSwitchEnvironmentPostProcessorTest {

    @Configuration(proxyBeanMethods = false)
    static class EmptyConfiguration {
    }

    private static ConfigurableApplicationContext start(Map<String, Object> properties, String... args) {
        return run(properties, null, args);
    }

    private static ConfigurableApplicationContext run(Map<String, Object> properties,
            ConfigurableEnvironment environment, String... args) {
        SpringApplication application = new SpringApplication(EmptyConfiguration.class);
        Map<String, Object> defaults = new HashMap<>(properties);
        defaults.put("spring.main.web-application-type", "none");
        defaults.put("spring.main.banner-mode", "off");
        if (environment != null) {
            application.setEnvironment(environment);
        }
        application.setDefaultProperties(defaults);
        application.setLogStartupInfo(false);
        return application.run(args);
    }

    /**
     * 带着给出的环境变量启动。装环境变量的属性源类型、名字都不变，只多出这几个变量：Spring Boot 认不认环境变量的名字，
     * 类型和名字都要对，换成别的属性源就和真正的应用不一样了。进程其余的环境变量照旧带着。
     */
    private static ConfigurableApplicationContext startWithEnvironmentVariables(Map<String, Object> variables,
            Map<String, Object> properties) {
        Map<String, Object> all = new HashMap<>(System.getenv());
        all.putAll(variables);
        ConfigurableEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new SystemEnvironmentPropertySource(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, all));
        return run(properties, environment);
    }

    private static Map<String, Object> map(String... pairs) {
        Map<String, Object> properties = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            properties.put(pairs[i], pairs[i + 1]);
        }
        return properties;
    }

    private static List<String> sourceNames(ConfigurableApplicationContext context) {
        return context.getEnvironment().getPropertySources().stream().map(PropertySource::getName).toList();
    }

    @Test
    void aSwitchWrittenTheFrameworkWayShouldReachKnife4j() {
        try (ConfigurableApplicationContext context = start(map(
                "fastddd.web.knife4j.enhance", "true",
                "fastddd.web.knife4j.production", "true"))) {
            assertThat(context.getEnvironment().getProperty("knife4j.enable")).isEqualTo("true");
            assertThat(context.getEnvironment().getProperty("knife4j.production")).isEqualTo("true");
            assertThat(sourceNames(context)).contains(ApiDocsSwitches.DERIVED_PROPERTY_SOURCE);
        }
    }

    @Test
    void aSwitchWrittenTheNativeWayShouldReachTheFrameworkSide() {
        try (ConfigurableApplicationContext context = start(map("springdoc.api-docs.enabled", "false"))) {
            assertThat(context.getEnvironment().getProperty("fastddd.web.openapi.enabled")).isEqualTo("false");
            assertThat(context.getEnvironment().getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        }
    }

    @Test
    void withTheDocumentsOffTheEnhancementShouldBeOverriddenEvenFromTheCommandLine() {
        try (ConfigurableApplicationContext context = start(map(
                "springdoc.api-docs.enabled", "false"), "--knife4j.enable=true")) {
            assertThat(context.getEnvironment().getProperty("knife4j.enable")).isEqualTo("false");
            assertThat(sourceNames(context).indexOf(ApiDocsSwitches.ENFORCED_PROPERTY_SOURCE))
                    .as("压过使用者配置的属性源排在命令行参数前面")
                    .isLessThan(sourceNames(context).indexOf("commandLineArgs"));
        }
    }

    @Test
    void aContradictionShouldStopTheStartupAndNameBothKeys(CapturedOutput output) {
        assertThatThrownBy(() -> start(map(
                "fastddd.web.openapi.enabled", "true",
                "springdoc.api-docs.enabled", "false")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fastddd.web.openapi.enabled")
                .hasMessageContaining("springdoc.api-docs.enabled")
                .hasMessageContaining("同一个设置的两个名字");
        assertThat(output).contains("fastddd.web.openapi.enabled").contains("springdoc.api-docs.enabled");
    }

    @Test
    void everyContradictionShouldBeListedInOneMessage() {
        assertThatThrownBy(() -> start(map(
                "fastddd.web.openapi.enabled", "true",
                "springdoc.api-docs.enabled", "false",
                "fastddd.web.knife4j.production", "true",
                "knife4j.production", "false",
                "knife4j.enable", "true")))
                .hasMessageContaining("一共 2 处")
                .hasMessageContaining("1. ")
                .hasMessageContaining("2. ")
                .hasMessageContaining("fastddd.web.knife4j.production")
                .hasMessageContaining("knife4j.production");
    }

    @Test
    void basicAuthWithoutCredentialsShouldStopTheStartup() {
        assertThatThrownBy(() -> start(map("knife4j.basic.enable", "true")))
                .hasMessageContaining("knife4j.basic.username")
                .hasMessageContaining("knife4j.basic.password");
    }

    @Test
    void configurationFilesShouldBeReadBeforeTheSwitchesAreResolved(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("docs.properties");
        Files.writeString(file, "fastddd.web.openapi.enabled=false\n", StandardCharsets.UTF_8);

        try (ConfigurableApplicationContext context = start(Map.of(),
                "--spring.config.additional-location=" + file.toUri())) {
            assertThat(context.getEnvironment().getProperty("fastddd.web.openapi.enabled")).isEqualTo("false");
            assertThat(context.getEnvironment().getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        }
    }

    @Test
    void withoutAnyOfTheseSwitchesNothingShouldBeAddedToTheEnvironment() {
        try (ConfigurableApplicationContext context = start(Map.of())) {
            assertThat(sourceNames(context)).noneMatch(name -> name.startsWith("fastdddWebApiDocs"));
        }
    }

    /**
     * 界面语言直接写成环境变量，照 knife4j 的文档写：应用起得来，knife4j 读到的是它绑得上的写法。
     * 评审第四轮发现这里起不来（{@code Configuration property name 'KNIFE4J_SETTING_LANGUAGE' is not valid}），
     * 所以环境变量走的是真的一样的一条路：装环境变量的属性源里真有这个变量。
     */
    @Test
    void theLanguageWrittenAsAnEnvironmentVariableShouldReachKnife4jWithoutStoppingTheStartup() {
        try (ConfigurableApplicationContext context = startWithEnvironmentVariables(
                Map.of("KNIFE4J_SETTING_LANGUAGE", "en-US"), Map.of())) {
            assertThat(context.getEnvironment().getProperty("knife4j.setting.language")).isEqualTo("EN");
        }
    }

    @Test
    void aLanguageKnife4jDoesNotHaveShouldStopTheStartupEvenWhenWrittenOnItsSide() {
        assertThatThrownBy(() -> startWithEnvironmentVariables(Map.of(), Map.of("knife4j.setting.language", "fr")))
                .hasMessageContaining("knife4j.setting.language")
                .hasMessageContaining("zh-CN 或 en-US")
                .hasMessageContaining("fr");
    }

    /**
     * 语言的值带着首尾的空白（{@code zh-CN }，.properties 文件里引号里面多打了一个空格就是这样）：Spring Boot 给 knife4j 绑定
     * 枚举时不在乎，1.1.3 上这样写的应用页面是中文。这里让 knife4j 自己的配置类按它被自动装配时的样子真的绑定一遍：
     * 应用起得来，knife4j 读到的是中文。评审第五轮指出这种值被框架拦成了启动失败。
     */
    @Test
    void aLanguageWithWhitespaceAroundItShouldReachKnife4jAsTheLanguageSpringBootBinds() {
        try (ConfigurableApplicationContext context = startWithKnife4jProperties(map("knife4j.setting.language", "zh-CN "))) {
            assertThat(context.getEnvironment().getProperty("knife4j.setting.language")).isEqualTo("zh-CN");
            assertThat(context.getBean(Knife4jProperties.class).getSetting().getLanguage().name()).isEqualTo("ZH_CN");
        }
    }

    /** 带着给出的配置启动，knife4j 自己的配置类在上下文里（{@link Knife4jPropertiesConfiguration}）。 */
    private static ConfigurableApplicationContext startWithKnife4jProperties(Map<String, Object> properties) {
        SpringApplication application = new SpringApplication(Knife4jPropertiesConfiguration.class);
        Map<String, Object> defaults = new HashMap<>(properties);
        defaults.put("spring.main.web-application-type", "none");
        defaults.put("spring.main.banner-mode", "off");
        application.setDefaultProperties(defaults);
        application.setLogStartupInfo(false);
        return application.run();
    }

    @Test
    void withoutKnife4jOnTheClasspathAConfiguredShieldShouldStopTheStartup() {
        SpringApplication application = new SpringApplication(EmptyConfiguration.class);
        application.setDefaultProperties(map(
                "spring.main.web-application-type", "none",
                "spring.main.banner-mode", "off",
                "fastddd.web.knife4j.production", "true"));
        application.setLogStartupInfo(false);
        // 相当于使用方在依赖里把 knife4j 排除了。框架按应用自己的类加载器判断 knife4j 在不在。
        application.setResourceLoader(new DefaultResourceLoader(new FilteredClassLoader("com.github.xiaoymin.knife4j")));

        assertThatThrownBy(() -> application.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fastddd.web.knife4j.production")
                .hasMessageContaining("类路径上没有 knife4j")
                .hasMessageContaining("knife4j-openapi3-jakarta-spring-boot-starter");
    }
}
