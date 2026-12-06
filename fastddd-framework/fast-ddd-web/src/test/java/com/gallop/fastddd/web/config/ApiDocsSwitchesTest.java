package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.core.enums.OpenAPILanguageEnums;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * {@link ApiDocsSwitches}：规则 1（同一个设置只认一处）、规则 2（增强自动打开）、规则 3（Basic 认证要有账号）、
 * 界面设置和文档关着时的处理。这里只测解析本身；装进环境、拦截地址、接上 knife4j 另有集成测试。
 *
 * @author gallop
 * @since 2026-12-06
 */
class ApiDocsSwitchesTest {

    /**
     * 装环境变量的属性源的名字。Spring Boot 认环境变量属性源，类型和名字都要对：类型是 {@link SystemEnvironmentPropertySource}，
     * 名字是它，环境变量的名字才按下划线切开、每段转成小写去对带点的写法。真正的应用里它就叫这个名字，这里照它；
     * 换一个名字，名字大小写混着写的就读不到，和真正的应用不一样。
     */
    private static final String ENVIRONMENT_VARIABLES = StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME;

    /** 界面语言这个设置项的名字。 */
    private static final String LANGUAGE = "language";

    /** 类路径上有 knife4j：就是这个测试自己的类加载器。框架按应用自己的类加载器判断 knife4j 在不在。 */
    private static final ClassLoader WITH_KNIFE4J = ApiDocsSwitchesTest.class.getClassLoader();

    /** 类路径上没有 knife4j：相当于使用方在依赖里把它排除了。 */
    private static final ClassLoader WITHOUT_KNIFE4J = new FilteredClassLoader("com.github.xiaoymin.knife4j");

    private final MockEnvironment env = new MockEnvironment();

    private ApiDocsSwitches withKnife4j() {
        return ApiDocsSwitches.resolve(env, WITH_KNIFE4J);
    }

    /**
     * 设一个环境变量。Spring 把真正的环境变量放在 {@link SystemEnvironmentPropertySource} 里，环境变量的写法
     * （{@code FASTDDD_WEB_OPENAPI_ENABLED}）只有这种属性源认；这里照它的样子放进去，不用去改进程的环境变量。
     * 属性源的名字要是 {@link #ENVIRONMENT_VARIABLES}，不然 Spring Boot 读这些名字的方式和真正的应用不一样。
     * 变量按设置的先后排列：有的测试要看「框架先枚举到哪个名字」。
     */
    private void setEnvironmentVariable(String name, String value) {
        MutablePropertySources sources = env.getPropertySources();
        Map<String, Object> variables = new LinkedHashMap<>();
        PropertySource<?> present = sources.get(ENVIRONMENT_VARIABLES);
        if (present != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> earlier = (Map<String, Object>) present.getSource();
            variables.putAll(earlier);
        }
        variables.put(name, value);
        SystemEnvironmentPropertySource source = new SystemEnvironmentPropertySource(ENVIRONMENT_VARIABLES, variables);
        if (present == null) {
            sources.addFirst(source);
        } else {
            sources.replace(ENVIRONMENT_VARIABLES, source);
        }
    }

    /** 按写法放进去：环境变量的写法当环境变量，其余当普通配置。 */
    private void setInEitherSpelling(String key, String value) {
        if (key.equals(ApiDocsSwitches.environmentSpelling(key))) {
            setEnvironmentVariable(key, value);
        } else {
            env.setProperty(key, value);
        }
    }

    private static void shouldMentionBothKeys(ApiDocsSwitches switches, String frameworkKey, String nativeKey) {
        assertThat(switches.problems()).as("问题一次列全").hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("同一个设置的两个名字")
                .contains(frameworkKey)
                .contains(nativeKey);
    }

    // ---------- 规则 1：同一个设置只认一处 ----------

    @Test
    void nothingConfiguredShouldLeaveEveryDefaultAlone() {
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isTrue();
        assertThat(switches.swaggerUiEnabled()).isTrue();
        assertThat(switches.knife4jPageEnabled()).isTrue();
        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.productionShield()).isFalse();
        assertThat(switches.basicAuthEnabled()).isFalse();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.derived()).isEmpty();
        assertThat(switches.enforced()).isEmpty();
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    @Test
    void theFrameworkSpellingShouldSwitchTheDocumentsOffTogetherWithSwaggerUi() {
        env.setProperty("fastddd.web.openapi.enabled", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isFalse();
        assertThat(switches.swaggerUiEnabled()).isFalse();
        assertThat(switches.derived()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "springdoc.api-docs.enabled", "false",
                "springdoc.swagger-ui.enabled", "false"));
    }

    @Test
    void theNativeSpellingShouldSwitchTheFrameworkSideOffToo() {
        env.setProperty("springdoc.api-docs.enabled", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isFalse();
        assertThat(switches.derived()).containsEntry("fastddd.web.openapi.enabled", "false");
        assertThat(switches.derived()).containsEntry("springdoc.swagger-ui.enabled", "false");
    }

    @Test
    void switchingOnlyThePageOffShouldLeaveTheDocumentsAlone() {
        env.setProperty("springdoc.swagger-ui.enabled", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isTrue();
        assertThat(switches.swaggerUiEnabled()).isFalse();
        assertThat(switches.derived()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    @Test
    void theSameValueOnBothSidesShouldBeFine() {
        env.setProperty("fastddd.web.openapi.enabled", "true");
        env.setProperty("springdoc.api-docs.enabled", "true");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    @Test
    void differentValuesOnBothSidesShouldFailStartupNamingBothKeys() {
        env.setProperty("fastddd.web.openapi.enabled", "true");
        env.setProperty("springdoc.api-docs.enabled", "false");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.openapi.enabled", "springdoc.api-docs.enabled");
    }

    @ParameterizedTest(name = "{0} / {1}")
    @CsvSource(delimiter = '|', value = {
            "fastddd.web.knife4j.enhance|knife4j.enable",
            "fastddd.web.knife4j.production|knife4j.production",
            "fastddd.web.knife4j.basic.enable|knife4j.basic.enable"})
    void eachKnife4jSwitchShouldAcceptEitherSpelling(String frameworkKey, String nativeKey) {
        boolean basicAuth = "knife4j.basic.enable".equals(nativeKey);
        env.setProperty(frameworkKey, "true");
        if (basicAuth) {
            env.setProperty("knife4j.basic.username", "admin");
            env.setProperty("knife4j.basic.password", "secret");
        }
        ApiDocsSwitches frameworkOnly = withKnife4j();
        assertThat(frameworkOnly.problems()).isEmpty();
        assertThat(frameworkOnly.derived()).containsEntry(nativeKey, "true");

        MockEnvironment nativeOnly = new MockEnvironment().withProperty(nativeKey, "true");
        if (basicAuth) {
            nativeOnly.withProperty("knife4j.basic.username", "admin").withProperty("knife4j.basic.password", "secret");
        }
        ApiDocsSwitches switches = ApiDocsSwitches.resolve(nativeOnly, WITH_KNIFE4J);
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).doesNotContainKey(nativeKey);

        nativeOnly.setProperty(frameworkKey, "false");
        shouldMentionBothKeys(ApiDocsSwitches.resolve(nativeOnly, WITH_KNIFE4J), frameworkKey, nativeKey);
    }

    @Test
    void basicCredentialsShouldUseEitherSpelling() {
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.password", "secret");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.basicUsername()).isEqualTo("admin");
        assertThat(switches.basicPassword()).isEqualTo("secret");
        assertThat(switches.derived()).containsEntry("knife4j.basic.username", "admin");
        assertThat(switches.derived()).doesNotContainKey("knife4j.basic.password");
        assertThat(switches.problems()).isEmpty();
    }

    @Test
    void aCredentialWrittenAsAnEmptyStringShouldNotHideTheOtherSpelling() {
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.basic.password", "secret");
        env.setProperty("knife4j.basic.username", "");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.basicUsername()).isEqualTo("admin");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.basic.username", "admin"));
    }

    @Test
    void basicCredentialsWrittenDifferentlyOnBothSidesShouldFailStartup() {
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.username", "root");
        env.setProperty("fastddd.web.knife4j.basic.password", "one");
        env.setProperty("knife4j.basic.password", "two");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(2);
        assertThat(switches.problems().get(0))
                .contains("fastddd.web.knife4j.basic.username").contains("knife4j.basic.username");
        assertThat(switches.problems().get(1))
                .contains("fastddd.web.knife4j.basic.password").contains("knife4j.basic.password");
    }

    @Test
    void aValueOtherThanTrueOrFalseShouldFailStartup() {
        env.setProperty("knife4j.enable", "yes");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("knife4j.enable").contains("yes").contains("true").contains("false");
        assertThat(switches.enhancementEnabled()).isFalse();
    }

    @Test
    void everyProblemShouldBeReportedInOneGo() {
        env.setProperty("fastddd.web.openapi.enabled", "true");
        env.setProperty("springdoc.api-docs.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "true");
        env.setProperty("knife4j.enable", "false");
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");

        assertThat(withKnife4j().problems()).hasSize(3);
    }

    // ---------- 文档关着 ----------

    /**
     * springdoc 注册 swagger-ui 要有接口文档的配置类（{@code SpringDocConfiguration}，它只在 {@code api-docs.enabled}
     * 时注册），接口文档关着时 swagger-ui 开不了：它的地址没有人接，会落到静态资源映射上被兜成 500。
     * 所以文档关着时 swagger-ui 一定关；写了 true 就提示它不起作用。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"springdoc.api-docs.enabled", "fastddd.web.openapi.enabled"})
    void withTheDocumentsOffASwitchedOnSwaggerUiShouldBeSwitchedOffWithAWarning(String documentsKey) {
        env.setProperty(documentsKey, "false");
        env.setProperty("springdoc.swagger-ui.enabled", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.swaggerUiEnabled()).isFalse();
        assertThat(switches.derived()).doesNotContainKey("springdoc.swagger-ui.enabled");
        assertThat(switches.enforced()).containsExactly(Map.entry("springdoc.swagger-ui.enabled", "false"));
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("springdoc.swagger-ui.enabled").contains(documentsKey);
    }

    @Test
    void withTheDocumentsOffASwitchedOnEnhancementShouldBeEnforcedOff() {
        env.setProperty("springdoc.api-docs.enabled", "false");
        env.setProperty("knife4j.enable", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.enable", "false"));
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("knife4j.enable");
    }

    @Test
    void withTheDocumentsOffTheFrameworkSpellingShouldBeEnforcedOffToo() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.enforced()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "knife4j.enable", "false",
                "fastddd.web.knife4j.enhance", "false"));
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("fastddd.web.knife4j.enhance");
    }

    @Test
    void withTheDocumentsOffOnlyTheAutoSwitchedOnEnhancementShouldNeedNoEnforcement() {
        env.setProperty("springdoc.api-docs.enabled", "false");
        env.setProperty("knife4j.production", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.enforced()).isEmpty();
        assertThat(switches.derived()).doesNotContainKey("knife4j.enable");
    }

    @Test
    void withTheDocumentsOffAConfiguredShieldShouldNotTakeEffectAndShouldBeWarnedAbout() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.production", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.productionShield()).isFalse();
        assertThat(switches.derived()).doesNotContainKeys("knife4j.enable", "knife4j.production");
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("接口文档关着").contains("fastddd.web.knife4j.production");
    }

    @Test
    void withTheDocumentsOffEverythingThatDoesNotTakeEffectShouldBeListedInOneWarning() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("knife4j.production", "true");
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.basic.password", "secret");
        env.setProperty("knife4j.setting.enable-footer", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.basicAuthEnabled()).isFalse();
        assertThat(switches.derived()).doesNotContainKeys("knife4j.enable", "knife4j.basic.enable",
                "knife4j.basic.username", "knife4j.basic.password", "knife4j.setting.enable-footer");
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("knife4j.production").contains("fastddd.web.knife4j.basic.enable")
                .contains("knife4j.setting.enable-footer")
                .as("账号和密码的值不能出现在启动日志里")
                .doesNotContain("admin").doesNotContain("secret");
    }

    @Test
    void withTheDocumentsOffASwitchedOnEnhancementAndConfiguredFeaturesShouldBeTwoWarnings() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "true");
        env.setProperty("fastddd.web.knife4j.production", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(2);
        assertThat(switches.warnings().get(0)).contains("fastddd.web.knife4j.enhance");
        assertThat(switches.warnings().get(1)).contains("fastddd.web.knife4j.production");
    }

    @Test
    void withTheDocumentsOffTheEnhancementSwitchWrittenDifferentlyOnBothSidesShouldFailStartup() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "false");
        env.setProperty("knife4j.enable", "true");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.enhance", "knife4j.enable");
    }

    @Test
    void withTheDocumentsOffTheShieldWrittenDifferentlyOnBothSidesShouldFailStartup() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.production", "true");
        env.setProperty("knife4j.production", "false");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.production", "knife4j.production");
    }

    @Test
    void withTheDocumentsOffAValueThatIsNotTrueOrFalseShouldStillBeReported() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("knife4j.production", "yes");
        env.setProperty("fastddd.web.knife4j.setting.enable-footer", "maybe");

        assertThat(withKnife4j().problems()).hasSize(2);
    }

    @Test
    void withTheDocumentsOffAnExplicitlySwitchedOffEnhancementNextToAShieldShouldBeFine() {
        // 文档关着时增强本来就开不了，显式关掉增强和「配了屏蔽」不算矛盾
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "false");
        env.setProperty("fastddd.web.knife4j.production", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
    }

    @Test
    void withTheDocumentsOffBasicAuthWithoutCredentialsShouldBeFine() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("knife4j.basic.enable", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
    }

    @Test
    void withTheDocumentsOffAKnife4jThatIsNotOnTheClasspathShouldNotMatter() {
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty("fastddd.web.knife4j.enhance", "true");
        env.setProperty("knife4j.basic.enable", "true");

        ApiDocsSwitches switches = ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J);

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.enforced()).as("接口文档关着时增强不可能开着")
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        "fastddd.web.knife4j.enhance", "false",
                        "knife4j.enable", "false"));
    }

    /** 没有 knife4j 时试的语言：Spring Boot 才绑得上的写法（zh.cn）、它也绑不上的（fr）；两种写法各写一遍。 */
    static Stream<Arguments> aLanguageKnife4jIsAskedAboutOnlyWhenKnife4jIsThere() {
        return Stream.of(
                arguments("knife4j.setting.language", "zh.cn"),
                arguments("knife4j.setting.language", "fr"),
                arguments("fastddd.web.knife4j.setting.language", "zh.cn"),
                arguments("fastddd.web.knife4j.setting.language", "fr"));
    }

    /**
     * 类路径上没有 knife4j 时没有人绑定它的语言，语言不查：配了界面设置项这件事由「类路径上没有 knife4j」那一条去说，
     * 问题是它一个，不能再多出一个语言的来，也不能因为找不到那个枚举出错。值要用得上 Spring Boot 的（评审第六轮指出：
     * 原来用的 {@code zh-CN }（多一个空格）不问 Spring Boot 就认了，走不到「knife4j 在不在」这一步，把那一处判断去掉测试照样通过）。
     */
    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("aLanguageKnife4jIsAskedAboutOnlyWhenKnife4jIsThere")
    void withoutKnife4jOnTheClasspathTheLanguageIsNotAskedAbout(String key, String value) {
        env.setProperty(key, value);

        assertThat(ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J).problems()).singleElement()
                .asString()
                .contains("类路径上没有 knife4j");
    }

    /** 文档关着时没有「类路径上没有 knife4j」那一条，更是什么都不查：不能因为一个没有人绑定的语言让应用起不来。 */
    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("aLanguageKnife4jIsAskedAboutOnlyWhenKnife4jIsThere")
    void withoutKnife4jOnTheClasspathADocumentsOffApplicationIsNotStoppedByTheLanguage(String key, String value) {
        env.setProperty("springdoc.api-docs.enabled", "false");
        env.setProperty(key, value);

        assertThat(ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J).problems()).isEmpty();
    }

    // ---------- 规则 2：增强自动打开 ----------

    @ParameterizedTest(name = "{0}")
    @CsvSource(value = {
            "fastddd.web.knife4j.production",
            "knife4j.production",
            "fastddd.web.knife4j.basic.enable",
            "knife4j.basic.enable"})
    void theProductionShieldAndBasicAuthShouldSwitchEnhancementOn(String key) {
        env.setProperty(key, "true");
        if (key.endsWith("basic.enable")) {
            env.setProperty("knife4j.basic.username", "admin");
            env.setProperty("knife4j.basic.password", "secret");
        }

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.derived()).containsEntry("knife4j.enable", "true");
    }

    @Test
    void theAutoSwitchedOnEnhancementShouldBeReportedOnBothSides() {
        env.setProperty("knife4j.production", "true");

        assertThat(withKnife4j().derived()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "knife4j.enable", "true",
                "fastddd.web.knife4j.enhance", "true",
                "fastddd.web.knife4j.production", "true"));
    }

    @Test
    void theProductionShieldSwitchedOffShouldNotSwitchEnhancementOn() {
        env.setProperty("knife4j.production", "false");
        env.setProperty("knife4j.basic.enable", "false");

        assertThat(withKnife4j().enhancementEnabled()).isFalse();
    }

    @Test
    void anySettingOnEitherSideShouldSwitchEnhancementOn() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");
        env.setProperty("knife4j.setting.enable-version", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.derived()).containsEntry("knife4j.enable", "true");
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-search", "false");
    }

    /** 1.1.3 的 openapi profile 里就写着 {@code setting.enable: true}，应用照着抄的很多。 */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fastddd.web.knife4j.setting.enable", "FASTDDD_WEB_KNIFE4J_SETTING_ENABLE"})
    void theGroupsOwnSwitchIsNotAPageSettingAndShouldNotSwitchEnhancementOn(String key) {
        setInEitherSpelling(key, "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.settingsEnabled()).isTrue();
        assertThat(switches.enhancementEnabled()).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fastddd.web.knife4j.setting.enable", "FASTDDD_WEB_KNIFE4J_SETTING_ENABLE"})
    void theGroupsOwnSwitchIsNotAPageSettingWithTheDocumentsOffEither(String key) {
        setInEitherSpelling(key, "true");
        env.setProperty("fastddd.web.openapi.enabled", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"knife4j.setting.enable-serach", "knife4j.setting.enable"})
    void anUnknownSettingNameOnKnife4jsSideShouldBeReportedAndShouldNotSwitchTheEnhancementOn(String key) {
        // knife4j 不认识的名字它自己不读，也不报错。名字写错时没有任何动静，不如提示一下。
        // knife4j 那边没有总开关：knife4j.setting.enable 也不是它的设置项。
        env.setProperty(key, "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("`" + key + "`");
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isFalse();
    }

    /**
     * knife4j 4.5.0 有这一项：首页的 markdown 内容直接写在配置里，不从 {@code home-custom-path} 指的文件读。
     * 两边写法都认，它也算「配了增强功能」。
     */
    @Test
    void theHomeContentWrittenDirectlyOnKnife4jsSideIsASetting() {
        env.setProperty("knife4j.setting.home-custom-location", "# My home");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.settings()).containsEntry("homecustomlocation", "# My home");
    }

    @Test
    void theHomeContentWrittenDirectlyInTheFrameworkSpellingShouldReachKnife4j() {
        env.setProperty("fastddd.web.knife4j.setting.home-custom-location", "# My home");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.derived()).containsEntry("knife4j.setting.home-custom-location", "# My home");
    }

    /**
     * 框架写法认的界面设置项就是 knife4j 4.5.0 的 {@code Knife4jSetting} 的全部字段：一个不多、一个不少，是不是布尔项也一致。
     * 评审时漏过一项（{@code home-custom-location}），用框架写法写它会启动失败。升级 knife4j 后这里会失败，清单要跟着改。
     */
    @Test
    void thePageSettingsShouldBeExactlyTheFieldsOfKnife4jsSettingClass() throws Exception {
        Map<String, Boolean> ours = new TreeMap<>();
        Field list = ApiDocsSwitches.class.getDeclaredField("PAGE_SETTINGS");
        list.setAccessible(true);
        for (Object setting : (List<?>) list.get(null)) {
            Method name = setting.getClass().getDeclaredMethod("name");
            Method flag = setting.getClass().getDeclaredMethod("flag");
            name.setAccessible(true);
            flag.setAccessible(true);
            ours.put((String) name.invoke(setting), (Boolean) flag.invoke(setting));
        }

        Map<String, Boolean> knife4js = new TreeMap<>();
        for (Field field : Knife4jSetting.class.getDeclaredFields()) {
            if (!field.isSynthetic() && !Modifier.isStatic(field.getModifiers())) {
                knife4js.put(field.getName().replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT),
                        field.getType() == boolean.class);
            }
        }

        assertThat(ours).as("框架认的界面设置项和 Knife4jSetting 的字段").isEqualTo(knife4js);
    }

    @Test
    void theLanguageWrittenOnKnife4jsSideTheWayKnife4jDocumentsItShouldReachKnife4jInAFormItCanBind() {
        // knife4j 的文档写的是 en-US，它的枚举常量名却是 EN，Spring Boot 绑定枚举只认常量名：knife4j 自己绑不上这个写法
        env.setProperty("knife4j.setting.language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).containsEntry("language", "en-US");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting.language", "EN"));
    }

    @Test
    void theLanguageAlreadyInAFormKnife4jBindsShouldBeLeftAlone() {
        env.setProperty("knife4j.setting.language", "EN");

        assertThat(withKnife4j().enforced()).isEmpty();
    }

    @Test
    void anExplicitlySwitchedOffEnhancementShouldNotSurviveAConfiguredShield() {
        env.setProperty("knife4j.enable", "false");
        env.setProperty("knife4j.production", "true");
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.password", "secret");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("knife4j.enable")
                .contains("knife4j.production")
                .contains("knife4j.basic.enable");
        assertThat(switches.derived()).doesNotContainKey("knife4j.enable");
    }

    @Test
    void anExplicitlySwitchedOffEnhancementShouldNotSurviveAConfiguredSetting() {
        env.setProperty("fastddd.web.knife4j.enhance", "false");
        env.setProperty("fastddd.web.knife4j.setting.language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("fastddd.web.knife4j.enhance")
                .contains("fastddd.web.knife4j.setting.language");
    }

    @Test
    void withoutKnife4jOnTheClasspathAConfiguredShieldShouldFailStartup() {
        env.setProperty("knife4j.production", "true");

        ApiDocsSwitches switches = ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J);

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0)).contains("knife4j.production").contains("类路径");
    }

    @Test
    void withoutKnife4jOnTheClasspathAnExplicitEnhancementShouldFailStartup() {
        env.setProperty("fastddd.web.knife4j.enhance", "true");

        assertThat(ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J).problems()).hasSize(1);
    }

    @Test
    void withoutKnife4jOnTheClasspathUnusedConfigurationShouldBeFine() {
        env.setProperty("knife4j.enable", "false");
        env.setProperty("knife4j.production", "false");
        env.setProperty("knife4j.basic.enable", "false");
        env.setProperty("knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.enabled", "true");

        assertThat(ApiDocsSwitches.resolve(env, WITHOUT_KNIFE4J).problems()).isEmpty();
    }

    // ---------- 规则 3：Basic 认证开了必须有账号 ----------

    @Test
    void basicAuthWithoutAnyCredentialsShouldFailStartup() {
        env.setProperty("knife4j.basic.enable", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("knife4j.basic.enable")
                .contains("knife4j.basic.username")
                .contains("knife4j.basic.password")
                .contains("fastddd.web.knife4j.basic.username");
    }

    @Test
    void basicAuthWithOnlyAPasswordShouldFailStartup() {
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.password", "secret");

        assertThat(withKnife4j().problems()).hasSize(1);
    }

    @Test
    void basicAuthWithBlankCredentialsShouldFailStartup() {
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.username", " ");
        env.setProperty("knife4j.basic.password", "");

        assertThat(withKnife4j().problems()).hasSize(1);
    }

    @Test
    void basicAuthWrittenOnTheFrameworkSideWithCredentialsShouldPass() {
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.basic.password", "secret");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.basicAuthEnabled()).isTrue();
        assertThat(switches.derived()).containsEntry("knife4j.basic.enable", "true");
    }

    @Test
    void credentialsWithoutBasicAuthShouldBeFine() {
        env.setProperty("knife4j.basic.username", "admin");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    // ---------- 界面设置 ----------

    @Test
    void aFrameworkSettingShouldBeCopiedToKnife4jAndNothingElseShouldBeAdded() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.derived()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "knife4j.enable", "true",
                "fastddd.web.knife4j.enhance", "true",
                "knife4j.setting.enable-search", "false"));
        assertThat(switches.settings()).containsExactly(Map.entry("enablesearch", "false"));
    }

    @Test
    void aNativeSettingNextToAFrameworkOneShouldNotBeOverridden() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");
        env.setProperty("knife4j.setting.enable-debug", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).doesNotContainKey("knife4j.setting.enable-debug");
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-search", "false");
    }

    @Test
    void nativeSettingsAloneShouldBeLeftToKnife4j() {
        env.setProperty("knife4j.setting.enable-version", "true");

        assertThat(withKnife4j().derived()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "knife4j.enable", "true",
                "fastddd.web.knife4j.enhance", "true"));
    }

    @Test
    void theCustomHomePageAndTheCustomCodeShouldBeConfigurableFromTheFrameworkSide() {
        env.setProperty("fastddd.web.knife4j.setting.enable-home-custom", "true");
        env.setProperty("fastddd.web.knife4j.setting.home-custom-path", "classpath:markdown/home.md");
        env.setProperty("fastddd.web.knife4j.setting.custom-code", "0");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-home-custom", "true");
        assertThat(switches.derived()).containsEntry("knife4j.setting.home-custom-path", "classpath:markdown/home.md");
        assertThat(switches.derived()).containsEntry("knife4j.setting.custom-code", "0");
    }

    @Test
    void englishShouldReachKnife4jUnderTheNameItCanBind() {
        env.setProperty("fastddd.web.knife4j.setting.language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).as("knife4j 的语言枚举里英文常量的名字是 EN，写 en-US 它自己绑不上")
                .containsEntry("knife4j.setting.language", "EN");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"zh-CN", "zh-cn", "ZH_CN"})
    void chineseSpellingsShouldReachKnife4jAsItWritesItself(String spelling) {
        env.setProperty("fastddd.web.knife4j.setting.language", spelling);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).containsEntry("knife4j.setting.language", "zh-CN");
    }

    @Test
    void anyOtherLanguageShouldFailStartup() {
        env.setProperty("fastddd.web.knife4j.setting.language", "fr");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("fastddd.web.knife4j.setting.language").contains("fr").contains("zh-CN").contains("en-US");
    }

    @Test
    void theLanguageWrittenDifferentlyOnBothSidesShouldCountAsOne() {
        env.setProperty("fastddd.web.knife4j.setting.language", "en-US");
        env.setProperty("knife4j.setting.language", "en");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).doesNotContainKey("knife4j.setting.language");
    }

    @Test
    void theSameSettingWithDifferentValuesOnBothSidesShouldFailStartup() {
        env.setProperty("fastddd.web.knife4j.setting.enable-open-api", "true");
        env.setProperty("knife4j.setting.enable-open-api", "false");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.setting.enable-open-api",
                "knife4j.setting.enable-open-api");
    }

    @Test
    void theSameSettingWithDifferentSpellingsShouldCountAsOne() {
        env.setProperty("knife4j.setting.enableSearch", "false");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).doesNotContainKeys("knife4j.setting.enable-search", "knife4j.setting.enableSearch");
        assertThat(switches.enhancementEnabled()).isTrue();
    }

    @Test
    void anUnknownSettingNameShouldFailStartupListingTheValidNames() {
        env.setProperty("fastddd.web.knife4j.setting.enable-serach", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("fastddd.web.knife4j.setting.enable-serach")
                .contains("enable-search")
                .contains("enable-swagger-models");
    }

    @Test
    void anInvalidSettingValueShouldFailStartup() {
        env.setProperty("fastddd.web.knife4j.setting.enable-debug", "maybe");

        assertThat(withKnife4j().problems()).hasSize(1);
    }

    @Test
    void theGroupSwitchShouldSwitchTheFrameworkSettingsOff() {
        env.setProperty("fastddd.web.knife4j.setting.enable", "false");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");
        env.setProperty("fastddd.web.knife4j.setting.enable-serach", "true");
        env.setProperty("knife4j.setting.enable-search", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).as("总开关关着时框架这边的设置项不参与：不比对、不校验").isEmpty();
        assertThat(switches.settingsEnabled()).isFalse();
        assertThat(switches.settings()).containsExactly(Map.entry("enablesearch", "true"));
        assertThat(switches.derived()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "knife4j.enable", "true",
                "fastddd.web.knife4j.enhance", "true"));
    }

    // ---------- 生产屏蔽、Basic 认证和自定义的接口文档地址 ----------

    @Test
    void theProductionShieldShouldRefuseADocumentsPathItDoesNotCover() {
        env.setProperty("knife4j.production", "true");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0)).contains("knife4j.production").contains("/openapi.json").contains("v3/api-docs");
    }

    @Test
    void theProductionShieldShouldAcceptAPrefixedDefaultPath() {
        env.setProperty("knife4j.production", "true");
        env.setProperty("springdoc.api-docs.path", "/api/v3/api-docs");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    @Test
    void basicAuthShouldRefuseADocumentsPathOutsideItsRules() {
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.basic.password", "secret");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0)).contains("knife4j.basic.include").contains("/openapi.json");
    }

    @Test
    void basicAuthShouldAcceptADocumentsPathCoveredByAnIncludeRule() {
        env.setProperty("fastddd.web.knife4j.basic.enable", "true");
        env.setProperty("fastddd.web.knife4j.basic.username", "admin");
        env.setProperty("fastddd.web.knife4j.basic.password", "secret");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");
        env.setProperty("knife4j.basic.include[0]", ".*?/openapi\\.json.*");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    // knife4j 的过滤器拿完整的请求地址（带 context path 和 servlet path）去匹配规则，这里也要按它来

    @Test
    void underAContextPathTheDefaultDocumentsAddressShouldStillCountAsCovered() {
        env.setProperty("server.servlet.context-path", "/v3");
        env.setProperty("springdoc.api-docs.path", "/api-docs");
        env.setProperty("fastddd.web.knife4j.production", "true");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    @Test
    void anIncludeRuleThatMissesTheContextPathShouldNotCountAsCovering() {
        // 规则只匹配不带 context path 的地址，knife4j 拿 /app/openapi.json 去比，对不上，接口文档就没有保护
        env.setProperty("server.servlet.context-path", "/app");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.password", "secret");
        env.setProperty("knife4j.basic.include[0]", "^/openapi\\.json$");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0)).contains("knife4j.basic.include").contains("/app/openapi.json");
    }

    @Test
    void anIncludeRuleMatchingTheWholeRequestAddressShouldCountAsCovering() {
        env.setProperty("server.servlet.context-path", "/app");
        env.setProperty("spring.mvc.servlet.path", "/api");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.password", "secret");
        env.setProperty("knife4j.basic.include[0]", "^/app/api/openapi\\.json$");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    @Test
    void aServletPathWrittenWithItsWildcardShouldCountTheSame() {
        // Spring MVC 的 servlet path 允许写成 /api/*，请求地址里没有那个星号
        env.setProperty("spring.mvc.servlet.path", "/api/*");
        env.setProperty("springdoc.api-docs.path", "/openapi.json");
        env.setProperty("knife4j.basic.enable", "true");
        env.setProperty("knife4j.basic.username", "admin");
        env.setProperty("knife4j.basic.password", "secret");
        env.setProperty("knife4j.basic.include[0]", "^/api/openapi\\.json$");

        assertThat(withKnife4j().problems()).isEmpty();
    }

    // ---------- knife4j 页面自身的限制 ----------

    @Test
    void theKnife4jPageShouldWarnAboutADocumentsPathItCannotRead() {
        env.setProperty("springdoc.api-docs.path", "/openapi.json");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("knife4j").contains("/openapi.json");
    }

    @Test
    void theKnife4jPageShouldNotWarnWhileItIsSwitchedOff() {
        env.setProperty("springdoc.api-docs.path", "/openapi.json");
        env.setProperty("fastddd.web.knife4j.enabled", "false");

        assertThat(withKnife4j().warnings()).isEmpty();
    }

    @Test
    void theKnife4jPageShouldWarnAboutTheManagementPort() {
        env.setProperty("springdoc.use-management-port", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("springdoc.use-management-port").contains("knife4j");
    }

    @Test
    void aDocumentsPathWithoutALeadingSlashShouldStillBeReadAsAnAddress() {
        // 拦截地址的处理器映射要求地址以 / 开头
        env.setProperty("springdoc.api-docs.path", "docs");
        env.setProperty("springdoc.swagger-ui.path", "ui.html");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.apiDocsPath()).isEqualTo("/docs");
        assertThat(switches.swaggerUiPath()).isEqualTo("/ui.html");
    }

    @Test
    void aSettingWrittenInSeveralPropertySourcesShouldUseTheFirstOne() {
        env.setProperty("fastddd.web.knife4j.setting.enable-footer", "false");
        env.setProperty("knife4j.setting.enable-search", "false");
        ((ConfigurableEnvironment) env).getPropertySources().addLast(new MapPropertySource("lower-precedence", Map.of(
                "fastddd.web.knife4j.setting.enable-footer", "true",
                "knife4j.setting.enable-search", "true")));

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).containsEntry("enablefooter", "false").containsEntry("enablesearch", "false");
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-footer", "false");
    }

    @Test
    void aSettingWrittenDifferentlyOnBothSidesInDifferentPropertySourcesShouldStillFailStartup() {
        // 两边写成不同的值，不能靠属性源的优先级悄悄取其中一个
        env.setProperty("fastddd.web.knife4j.setting.enable-footer", "false");
        ((ConfigurableEnvironment) env).getPropertySources().addLast(new MapPropertySource("lower-precedence", Map.of(
                "knife4j.setting.enable-footer", "true")));

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.setting.enable-footer", "knife4j.setting.enable-footer");
    }

    // ---------- 环境变量 ----------

    @Test
    void switchesWrittenAsEnvironmentVariablesShouldBeRead() {
        setEnvironmentVariable("FASTDDD_WEB_OPENAPI_ENABLED", "false");

        assertThat(withKnife4j().documentsEnabled()).isFalse();
        assertThat(withKnife4j().derived()).containsEntry("springdoc.api-docs.enabled", "false");
        assertThat(withKnife4j().warnings()).as("真正的环境变量读得到，不用提示").isEmpty();
    }

    /** 配置文件里另有同一个开关的 dotted 写法时，按属性源的优先级取：环境变量在配置文件前面。 */
    @Test
    void anEnvironmentVariableShouldWinOverAPropertiesFile() {
        env.setProperty("springdoc.api-docs.enabled", "true");
        setEnvironmentVariable("FASTDDD_WEB_OPENAPI_ENABLED", "false");

        assertThat(withKnife4j().documentsEnabled()).isFalse();
    }

    @Test
    void settingsWrittenAsEnvironmentVariablesShouldBeRead() {
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "false");
        setEnvironmentVariable("FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE", "en-US");
        setEnvironmentVariable("FASTDDD_WEB_KNIFE4J_SETTING_ENABLE_FOOTER_CUSTOM", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.derived()).containsEntry("knife4j.setting.language", "EN")
                .containsEntry("knife4j.setting.enable-footer-custom", "false");
    }

    /** 全部小写的名字也读：Spring Boot 读环境变量认全部小写和全部大写两种，框架一样。 */
    @Test
    void aSettingInAnEnvironmentVariableWrittenInLowerCaseShouldBeRead() {
        setEnvironmentVariable("fastddd_web_knife4j_setting_language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.derived()).containsEntry("knife4j.setting.language", "EN");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 环境变量的名字全部小写或者全部大写的，Spring Boot 读得到，框架也读，不用提示。 */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"knife4j_enable", "KNIFE4J_ENABLE"})
    void anEnvironmentVariableShouldBeReadInLowerCaseOrInUpperCase(String name) {
        setEnvironmentVariable(name, "true");

        assertThat(Binder.get(env).bind("knife4j.enable", Boolean.class).isBound()).as("Spring Boot 读得到").isTrue();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.warnings()).isEmpty();
    }

    /**
     * 名字大小写混着写的环境变量（{@code Knife4j_Enable}，Windows 上 {@code set Knife4j_Enable=true} 就是这个名字）
     * Spring Boot 照样读得到：它把环境变量的名字按下划线切开、每段转成小写，再去对带点的写法，不看大小写，也不分系统。
     * knife4j 读得到，框架也读，不然就成了「框架不认、knife4j 认」。同一个设置又用带点的写法写在配置文件里时，
     * 和 Spring Boot 一样取环境变量的值（环境变量在配置文件前面）。
     */
    @Test
    void anEnvironmentVariableWrittenInMixedCaseShouldBeReadLikeSpringBootReadsIt() {
        setEnvironmentVariable("Knife4j_Enable", "true");
        setEnvironmentVariable("Knife4j_Setting_EnableSearch", "false");
        env.setProperty("knife4j.setting.enable-search", "true");

        assertThat(Binder.get(env).bind("knife4j.enable", Boolean.class).isBound()).as("Spring Boot 读得到").isTrue();
        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null))
                .as("Spring Boot 读到的值").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 框架写法的开关一样：环境变量写法的名字不分大小写都读。 */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Fastddd_Web_Knife4j_Enhance", "FASTDDD_WEB_KNIFE4J_ENHANCE"})
    void aFrameworkSideSwitchWrittenInAnEnvironmentVariableShouldBeRead(String name) {
        setEnvironmentVariable(name, "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 框架写法的界面设置也一样，读到以后照常折算到 knife4j 那边。 */
    @Test
    void aFrameworkSideSettingWrittenInMixedCaseInAnEnvironmentVariableShouldBeRead() {
        setEnvironmentVariable("Fastddd_Web_Knife4j_Setting_EnableFooterCustom", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablefootercustom", "false");
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-footer-custom", "false");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 名字这样的环境变量有时只是拿来当占位符的来源：{@code fastddd.web.knife4j.basic.password: ${Knife4j_Basic_Password}}。 */
    @Test
    void anEnvironmentVariableWrittenInMixedCaseNextToTheDottedSpellingShouldNotBeReported() {
        env.setProperty("fastddd.web.knife4j.basic.password", "${Knife4j_Basic_Password}");
        env.setProperty("fastddd.web.knife4j.basic.username", "doc-user");
        setEnvironmentVariable("Knife4j_Basic_Password", "the-password");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 配置文件里写了环境变量的写法，同一个开关又用环境变量配了：开关生效，不用提示。 */
    @Test
    void anEnvironmentVariableSpellingInAPropertiesFileNextToTheRealEnvironmentVariableShouldNotBeReported() {
        env.setProperty("KNIFE4J_ENABLE", "true");
        setEnvironmentVariable("Knife4j_Enable", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 环境变量里名字写错的设置项由「名字写错」那条提示去说，不算成「写在配置文件里」。 */
    @Test
    void aSettingNameWrittenWrongInAnEnvironmentVariableIsNotReportedAsWrittenInAPropertiesFile() {
        setEnvironmentVariable("KNIFE4J_SETTING_ENABEL_SEARCH", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("KNIFE4J_SETTING_ENABEL_SEARCH").doesNotContain("配置文件");
    }

    /**
     * 同一个设置项在一个属性源里有几种写法（Linux 上 {@code Knife4j_Setting_EnableSearch} 和 {@code KNIFE4J_SETTING_ENABLE_SEARCH}
     * 可以同时存在），Spring Boot 读哪一个不看枚举的顺序：和带点的写法对得上的名字先读。框架取的值要和它读到的一样，
     * 不然 knife4j 页面上搜索关着，框架却认为是开着。
     */
    @Test
    void oneSettingWrittenAsSeveralEnvironmentVariablesShouldTakeTheValueSpringBootReads() {
        setEnvironmentVariable("Knife4j_Setting_EnableSearch", "false");
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "true");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null))
                .as("Spring Boot 读到的值").isTrue();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "true");
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 两边写的值不同才算矛盾。knife4j 那边有几种写法时，拿来比的是 Spring Boot 读到的那个值：和框架这边的相同就不是矛盾。 */
    @Test
    void aConflictIsJudgedOnTheValueSpringBootReadsNotOnTheFirstSpelling() {
        setEnvironmentVariable("Knife4j_Setting_EnableSearch", "false");
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "true");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "true");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null)).isTrue();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).containsEntry("enablesearch", "true");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 提示里写的「哪个键 = 什么值」是 Spring Boot 读到的那一处写法。 */
    @Test
    void aConflictMessageNamesTheSpellingSpringBootReads() {
        setEnvironmentVariable("Knife4j_Setting_EnableSearch", "false");
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "true");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");

        ApiDocsSwitches switches = withKnife4j();

        shouldMentionBothKeys(switches, "fastddd.web.knife4j.setting.enable-search", "KNIFE4J_SETTING_ENABLE_SEARCH");
        assertThat(switches.problems().get(0))
                .contains("`KNIFE4J_SETTING_ENABLE_SEARCH` = true")
                .contains("`fastddd.web.knife4j.setting.enable-search` = false")
                .doesNotContain("Knife4j_Setting_EnableSearch");
    }

    /**
     * 同一个设置项在几个属性源里写了一样的值：Spring Boot 读的是优先级最高的那个属性源里的（环境变量在配置文件前面），
     * 提示里写的也是它。
     */
    @Test
    void aMessageNamesTheSpellingInThePropertySourceSpringBootReads() {
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "false");
        env.setProperty("knife4j.setting.enable-search", "false");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "true");

        ApiDocsSwitches switches = withKnife4j();

        shouldMentionBothKeys(switches, "fastddd.web.knife4j.setting.enable-search", "KNIFE4J_SETTING_ENABLE_SEARCH");
    }

    /**
     * 读不到的环境变量名字不算设置，并且提示。名字差一点就读不到（多一个下划线、夹一个横线）：Spring Boot 先拿按带点的
     * 写法生成的那几个候选名字去找，找不到再把名字按下划线切开、每段转成小写去对，那时段数要对得上——{@code ENABLE_SEARCH}
     * 是两段，对不上 {@code enable-search} 这一段。读得到读不到不在测试里推，每个用例都先用 Spring Boot 的 Binder 量过。
     * 读不到时 knife4j 读不到这项设置，框架也不能把它算成「配了界面设置」——算了增强就跟着自动打开，而设置本身到不了 knife4j。
     * 提示改成读得到的名字。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"KNIFE4J_SETTING__ENABLE_SEARCH", "KNIFE4J_SETTING_ENABLE-_SEARCH", "KNIFE4J_SETTING_ENABLE_SEARCH_"})
    void anEnvironmentVariableSpringBootCannotReadIsNotASettingAndIsReported(String name) {
        setEnvironmentVariable(name, "false");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", String.class).isBound())
                .as("Spring Boot 读不到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`" + name + "` 改成 `KNIFE4J_SETTING_ENABLE_SEARCH`")
                .doesNotContain("配置文件");
    }

    /** 框架写法的设置项一样。 */
    @Test
    void aFrameworkSideSettingInAnEnvironmentVariableSpringBootCannotReadIsNotASettingAndIsReported() {
        setEnvironmentVariable("Fastddd_Web_Knife4j_Setting__Enable_Search", "false");

        assertThat(Binder.get(env).bind("fastddd.web.knife4j.setting.enable-search", String.class).isBound()).isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains(
                "`Fastddd_Web_Knife4j_Setting__Enable_Search` 改成 `FASTDDD_WEB_KNIFE4J_SETTING_ENABLE_SEARCH`");
    }

    /** 读不到的那个写法不生效，别处写对的照常生效；读不到的还是要提示。 */
    @Test
    void anEnvironmentVariableSpringBootCannotReadIsStillReportedWhenTheSettingIsConfiguredElsewhere() {
        setEnvironmentVariable("KNIFE4J_SETTING__ENABLE_SEARCH", "true");
        env.setProperty("knife4j.setting.enable-search", "false");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null)).isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`KNIFE4J_SETTING__ENABLE_SEARCH` 改成 `KNIFE4J_SETTING_ENABLE_SEARCH`");
    }

    /** {@code springdoc.swagger-ui.path} 也是框架读的配置：它的环境变量名字读不到时一样提示。 */
    @Test
    void anEnvironmentVariableForTheSwaggerUiPathSpringBootCannotReadIsNotReadAndIsReported() {
        setEnvironmentVariable("SPRINGDOC_SWAGGER__UI_PATH", "/ui");

        assertThat(Binder.get(env).bind("springdoc.swagger-ui.path", String.class).isBound()).isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.swaggerUiPath()).isEqualTo("/swagger-ui.html");
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`SPRINGDOC_SWAGGER__UI_PATH` 改成 `SPRINGDOC_SWAGGER_UI_PATH`");
    }

    /**
     * 读不到的变量有时只是拿来给占位符提供值的（{@code springdoc.api-docs.enabled: ${SPRINGDOC__API_DOCS_ENABLED:true}}），
     * 这样用它是有效果的：占位符按名字取值，不看名字合不合规范。所以提示不能说「不会有任何效果」，改名字时占位符里的
     * 名字要一起改，不然占位符取不到值、用了默认值。
     */
    @Test
    void anUnreadableEnvironmentVariableFeedingAPlaceholderTakesEffectAndTheWarningSaysSo() {
        setEnvironmentVariable("SPRINGDOC__API_DOCS_ENABLED", "false");
        env.setProperty("springdoc.api-docs.enabled", "${SPRINGDOC__API_DOCS_ENABLED:true}");

        assertThat(Binder.get(env).bind("springdoc.api-docs.enabled", Boolean.class).orElse(null)).isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).as("占位符取得到值").isFalse();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`SPRINGDOC__API_DOCS_ENABLED` 改成 `SPRINGDOC_API_DOCS_ENABLED`")
                .contains("如果不是只拿来给 `${…}` 占位符提供值")
                .doesNotContain("不会有任何效果");
    }

    // ---------- 界面设置的值写成占位符，以及列不出名字的属性源 ----------

    /**
     * 界面设置的值常常写成占位符，按环境覆盖：{@code enable-search: ${KNIFE4J_ENABLE_SEARCH:false}}。Spring Boot 绑定 knife4j 的
     * 配置时读到的是解析以后的值，框架读到的也必须是它，读的是哪一处写法也要问它：按「哪一处写法的值等于读到的值」去找，
     * 占位符的字面对不上，设置就被悄悄丢了——增强没有自动打开，设置也没有交给 knife4j，日志里什么都没有。
     */
    @Test
    void aSettingWrittenWithAPlaceholderShouldBeReadWithTheValueSpringBootBinds() {
        env.setProperty("knife4j.setting.enable-search", "${SEARCH:false}");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null))
                .as("Spring Boot 绑定的值").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.enhancementEnabled()).isTrue();
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
    }

    /** 环境变量里放的是占位符时一样。 */
    @Test
    void aSettingInAnEnvironmentVariableHoldingAPlaceholderShouldBeReadWithTheValueSpringBootBinds() {
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "${SEARCH:false}");
        setEnvironmentVariable("SEARCH", "true");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null)).isTrue();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "true");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 框架写法的设置项写成占位符：读到，并且补给 knife4j。 */
    @Test
    void aFrameworkSideSettingWrittenWithAPlaceholderShouldBeReadAndHandedToKnife4j() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "${SEARCH:true}");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "true");
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).containsEntry("knife4j.setting.enable-search", "true");
    }

    /** 两边的值通过占位符给出来、互相矛盾：照样报出来，提示里写的是解析以后的值。 */
    @Test
    void aConflictThroughPlaceholdersShouldStillBeReported() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "${SEARCH:true}");
        env.setProperty("knife4j.setting.enable-search", "${OTHER:false}");

        ApiDocsSwitches switches = withKnife4j();

        shouldMentionBothKeys(switches, "fastddd.web.knife4j.setting.enable-search", "knife4j.setting.enable-search");
        assertThat(switches.problems().get(0))
                .contains("`fastddd.web.knife4j.setting.enable-search` = true")
                .contains("`knife4j.setting.enable-search` = false");
    }

    /** 提示里写的「哪个键」是 Spring Boot 读到的那一处写法，占位符也一样。 */
    @Test
    void aConflictThroughPlaceholdersNamesTheSpellingSpringBootReads() {
        setEnvironmentVariable("Knife4j_Setting_EnableSearch", "${SEARCH:false}");
        setEnvironmentVariable("KNIFE4J_SETTING_ENABLE_SEARCH", "${SEARCH:true}");
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "false");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null)).isTrue();
        ApiDocsSwitches switches = withKnife4j();

        shouldMentionBothKeys(switches, "fastddd.web.knife4j.setting.enable-search", "KNIFE4J_SETTING_ENABLE_SEARCH");
        assertThat(switches.problems().get(0))
                .contains("`KNIFE4J_SETTING_ENABLE_SEARCH` = true")
                .doesNotContain("Knife4j_Setting_EnableSearch");
    }

    /** 占位符解析出来的值不合法也要报。 */
    @Test
    void anInvalidValueComingFromAPlaceholderShouldStillBeReported() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "${SEARCH:yes}");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("`fastddd.web.knife4j.setting.enable-search` 的值只能是 true 或 false，现在是「yes」");
    }

    /** 语言写成占位符：到 knife4j 时是它绑得上的写法。 */
    @Test
    void theLanguageWrittenWithAPlaceholderShouldReachKnife4jInAFormItCanBind() {
        env.setProperty("knife4j.setting.language", "${LANG:en-US}");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting.language", "EN"));
    }

    /**
     * 列不出名字的属性源（JNDI 那一类）里的设置项 Spring Boot 也读得到。框架是一个设置项一个设置项地问它读没读到，
     * 不靠列出属性源里的名字，所以这里的也算：不然又成了「knife4j 认、框架不认」。
     */
    @Test
    void aSettingInAPropertySourceWhoseNamesCannotBeListedShouldBeReadToo() {
        env.getPropertySources().addLast(new PropertySource<Map<String, Object>>("notListable",
                Map.of("knife4j.setting.enable-search", "false")) {
            @Override
            public Object getProperty(String name) {
                return getSource().get(name);
            }
        });

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null)).isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.enhancementEnabled()).isTrue();
    }

    /**
     * 开关的环境变量名字读不到时更要提示：以为关掉的接口文档，其实开着。带点的写法里有一段带横线的（{@code api-docs}），
     * 环境变量里这一段写成 {@code API_DOCS}；中间多打一个下划线就多出一段，Spring Boot 读不到。
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource({"SPRINGDOC__API_DOCS_ENABLED, springdoc.api-docs.enabled",
            "SPRINGDOC_SWAGGER__UI_ENABLED, springdoc.swagger-ui.enabled"})
    void anEnvironmentVariableForASwitchSpringBootCannotReadIsNotReadAndIsReported(String name, String key) {
        setEnvironmentVariable(name, "false");

        assertThat(Binder.get(env).bind(key, Boolean.class).isBound()).as("Spring Boot 读不到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`" + name + "` 改成 `" + ApiDocsSwitches.environmentSpelling(key) + "`");
    }

    /**
     * 开关的名字里没有带横线的段时，多打的下划线 Spring Boot 不在乎（空的那一段不算）：读得到，另一边照样补上，不提示。
     * 所以「名字里有双下划线就是写错了」这样的猜测不对，读得到读不到要问 Spring Boot。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"FASTDDD_WEB_OPENAPI__ENABLED", "FASTDDD_WEB_OPENAPI_ENABLED_"})
    void extraUnderscoresInASwitchNameAreIgnoredBySpringBootSoItIsReadAndNotReported(String name) {
        setEnvironmentVariable(name, "false");

        assertThat(Binder.get(env).bind("fastddd.web.openapi.enabled", Boolean.class).isBound()).as("Spring Boot 读得到").isTrue();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.derived()).containsEntry("springdoc.api-docs.enabled", "false");
        assertThat(switches.warnings()).isEmpty();
    }

    /**
     * Spring Boot 读得到的环境变量名字不止全大写那一种：大小写混着写的、去掉横线的、全小写的、段里带着横线的都读得到
     * （它按下划线切开、每段转成小写再去比）。读得到的都不提示。提示「读不到」之前先问 Spring Boot，不自己按名字的样子猜。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Knife4j_Setting_EnableSearch", "KNIFE4J_SETTING_ENABLESEARCH", "knife4j_setting_enablesearch",
            "knife4j_setting_enable_search", "KNIFE4J_SETTING_ENABLE-SEARCH"})
    void everySpellingOfASettingSpringBootReadsIsReadAndNotReported(String name) {
        setEnvironmentVariable(name, "false");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null))
                .as("Spring Boot 读得到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 配置文件里名字大小写混着写的环境变量写法：Spring Boot 读不到，由「写在配置文件里」那条提示说，只说一遍。 */
    @Test
    void anEnvironmentVariableSpellingInMixedCaseInAPropertiesFileIsReportedOnce() {
        env.setProperty("Knife4j_Setting_EnableSearch", "false");

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", String.class).isBound())
                .as("Spring Boot 读不到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`Knife4j_Setting_EnableSearch` 改成 `knife4j.setting.enable-search`");
    }

    /**
     * 配置文件里环境变量的写法多打了一个下划线（{@code SPRINGDOC__API_DOCS_ENABLED}）：Spring Boot 读不到，以为关掉的
     * 接口文档其实开着。也要提示，不能因为名字和全大写的写法差一个下划线就不吭声。
     */
    @Test
    void anEnvironmentVariableSpellingWithAnExtraUnderscoreInAPropertiesFileIsReported() {
        env.setProperty("SPRINGDOC__API_DOCS_ENABLED", "false");

        assertThat(Binder.get(env).bind("springdoc.api-docs.enabled", String.class).isBound())
                .as("Spring Boot 读不到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isTrue();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("`SPRINGDOC__API_DOCS_ENABLED` 改成 `springdoc.api-docs.enabled`");
    }

    /**
     * Spring Boot 认环境变量的写法，除了属性源的类型还看属性源的名字（{@code systemEnvironment}）。名字不是的
     * {@link SystemEnvironmentPropertySource} 里，大小写混着写的名字它读不到：框架也不算成设置项，提示改成读得到的写法。
     */
    @Test
    void aMixedCaseNameInASystemEnvironmentPropertySourceUnderAnotherNameIsNotReadAndIsReported() {
        env.getPropertySources().addFirst(new SystemEnvironmentPropertySource("testEnvironmentVariables",
                Map.of("Knife4j_Setting_EnableSearch", "false")));

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", String.class).isBound())
                .as("Spring Boot 读不到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`Knife4j_Setting_EnableSearch` 改成 `KNIFE4J_SETTING_ENABLE_SEARCH`");
    }

    /**
     * 同样的属性源里全大写的写法 Spring Boot 读得到（Spring 自己把点和横线换成下划线去找）：框架也读。
     * 所以不能只认名字是 {@code systemEnvironment} 的属性源，读得到读不到要问 Spring Boot。
     */
    @Test
    void anUpperCaseNameInASystemEnvironmentPropertySourceUnderAnotherNameIsRead() {
        env.getPropertySources().addFirst(new SystemEnvironmentPropertySource("testEnvironmentVariables",
                Map.of("KNIFE4J_SETTING_ENABLE_SEARCH", "false")));

        assertThat(Binder.get(env).bind("knife4j.setting.enable-search", Boolean.class).orElse(null))
                .as("Spring Boot 读得到").isFalse();
        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).containsEntry("enablesearch", "false");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 提示里给的带点写法要用 knife4j 自己的设置项名，照着改才生效：{@code knife4j.setting.enablesearch} 不是设置项。 */
    @Test
    void theDottedSpellingSuggestedForASettingInAPropertiesFileShouldBeTheSettingAsKnife4jNamesIt() {
        env.setProperty("KNIFE4J_SETTING_ENABLESEARCH", "true");

        assertThat(withKnife4j().warnings()).hasSize(1);
        assertThat(withKnife4j().warnings().get(0))
                .contains("`KNIFE4J_SETTING_ENABLESEARCH` 改成 `knife4j.setting.enable-search`");
    }

    /**
     * 环境变量的写法 Spring Boot 只在真正的环境变量里认，写在配置文件里它读不到：springdoc、knife4j 的配置绑不到，
     * 框架也不读，不然就成了「框架认、knife4j 不认」。读不到时提示一下，不然写了没有任何动静。
     */
    @Test
    void theEnvironmentVariableSpellingWrittenInAPropertiesFileShouldBeReportedNotRead() {
        env.setProperty("KNIFE4J_ENABLE", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("`KNIFE4J_ENABLE`").contains("`knife4j.enable`");
    }

    /**
     * 配置键里的连字符也要折算进环境变量的写法（{@code springdoc.api-docs.enabled} →
     * {@code SPRINGDOC_API_DOCS_ENABLED}），不然这种写法认不出来，写了没有任何动静。
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(value = {"SPRINGDOC_API_DOCS_ENABLED|springdoc.api-docs.enabled",
            "SPRINGDOC_SWAGGER_UI_ENABLED|springdoc.swagger-ui.enabled"}, delimiter = '|')
    void theEnvironmentVariableSpellingOfAKeyWithHyphensWrittenInAPropertiesFileShouldBeReported(
            String name, String dotted) {
        env.setProperty(name, "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).as("写在配置文件里的环境变量写法读不到").isTrue();
        assertThat(switches.swaggerUiEnabled()).isTrue();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0)).contains("`" + name + "` 改成 `" + dotted + "`");
    }

    @Test
    void theEnvironmentVariableSpellingWrittenInLowerCaseInAPropertiesFileShouldBeReportedToo() {
        // 大小写不同的同一种写法 Spring Boot 一样读不到
        env.setProperty("knife4j_enable", "true");
        env.setProperty("fastddd_web_knife4j_setting_language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`knife4j_enable`").contains("`knife4j.enable`")
                .contains("`fastddd_web_knife4j_setting_language` 改成 `fastddd.web.knife4j.setting.language`");
    }

    @Test
    void aSettingWrittenAsAnEnvironmentVariableInAPropertiesFileShouldBeReported() {
        env.setProperty("FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE", "en-US");
        env.setProperty("FASTDDD_WEB_KNIFE4J_SETTING_ENABLE_FOOTER_CUSTOM", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE` 改成 `fastddd.web.knife4j.setting.language`")
                .contains("`FASTDDD_WEB_KNIFE4J_SETTING_ENABLE_FOOTER_CUSTOM` 改成 "
                        + "`fastddd.web.knife4j.setting.enable-footer-custom`")
                .doesNotContain("总开关");
    }

    /**
     * 配置文件里用环境变量的写法写了名字写错的界面设置项：只提示一条，说的是「名字写错了」并列出可用的设置项。
     * 不说「改成 {@code knife4j.setting.enable-serach}」——照着改了名字还是错的。
     */
    @Test
    void aMisspelledSettingWrittenAsAnEnvironmentVariableInAPropertiesFileIsReportedOnce() {
        env.setProperty("knife4j_setting_enable_serach", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).isEmpty();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`knife4j_setting_enable_serach` 不是 knife4j 的界面设置项")
                .contains("enable-search")
                .doesNotContain("改成");
    }

    /** 框架写法的设置项名字写错了是启动失败，写法是环境变量的也一样（和带点写法写错了一样）。 */
    @Test
    void aMisspelledFrameworkSideSettingWrittenAsAnEnvironmentVariableInAPropertiesFileShouldFailStartup() {
        env.setProperty("fastddd_web_knife4j_setting_enable_serach", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("`fastddd_web_knife4j_setting_enable_serach` 不是 knife4j 的界面设置项")
                .contains("enable-search");
        assertThat(switches.warnings()).isEmpty();
    }

    /** 这种写法有时只是拿来当占位符的来源：{@code fastddd.web.knife4j.basic.password: ${KNIFE4J_BASIC_PASSWORD}}。 */
    @Test
    void theEnvironmentVariableSpellingNextToTheDottedSpellingShouldNotBeReported() {
        env.setProperty("fastddd.web.knife4j.basic.password", "${KNIFE4J_BASIC_PASSWORD}");
        env.setProperty("KNIFE4J_BASIC_PASSWORD", "the-password");
        env.setProperty("fastddd.web.knife4j.basic.username", "doc-user");

        assertThat(withKnife4j().problems()).isEmpty();
        assertThat(withKnife4j().warnings()).isEmpty();
    }

    @Test
    void theEnvironmentVariableSpellingOfASettingNextToTheDottedSpellingShouldNotBeReported() {
        env.setProperty("knife4j.setting.enable-search", "false");
        env.setProperty("KNIFE4J_SETTING_ENABLE_SEARCH", "true");

        assertThat(withKnife4j().problems()).isEmpty();
        assertThat(withKnife4j().warnings()).isEmpty();
    }

    /** 上一条那样处理的依据。哪天 Spring Boot 读得到了，这里会失败，框架的处理要跟着改。 */
    @Test
    void springBootDoesNotReadTheEnvironmentVariableSpellingFromPropertiesFilesEither() {
        env.setProperty("SPRINGDOC_API_DOCS_ENABLED", "false");

        assertThat(Binder.get(env).bind("springdoc.api-docs.enabled", Boolean.class).isBound()).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"springdoc.apiDocs.enabled", "springdoc.api_docs.enabled"})
    void aSwitchWrittenInAnotherNotationSpringBootAcceptsShouldBeRead(String key) {
        // Spring Boot 绑定配置时不只认 kebab-case，apiDocs、api_docs 这几种写法它都认。
        // 框架读开关要和它看到的一样，否则就成了「Spring Boot 认、框架不认」：springdoc 关了，框架没把入口关掉。
        env.setProperty(key, "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isFalse();
        assertThat(switches.derived()).containsEntry("fastddd.web.openapi.enabled", "false");
    }

    @Test
    void theSwaggerUiSwitchWrittenInCamelCaseShouldBeRead() {
        env.setProperty("springdoc.swaggerUi.enabled", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.documentsEnabled()).isTrue();
        assertThat(switches.swaggerUiEnabled()).isFalse();
    }

    // ---------- 装进环境之后再解析一次 ----------

    /**
     * 把一次解析的结果装进环境，和 {@link ApiDocsSwitchEnvironmentPostProcessor} 做的一样。Boot 启动时还会在环境
     * 最前面挂上 configurationProperties（Spring Boot 绑定配置用的那一层），这里一起挂上。
     */
    private void install(ApiDocsSwitches switches) {
        MutablePropertySources sources = ((ConfigurableEnvironment) env).getPropertySources();
        if (!switches.enforced().isEmpty()) {
            sources.addFirst(new MapPropertySource(ApiDocsSwitches.ENFORCED_PROPERTY_SOURCE,
                    new HashMap<String, Object>(switches.enforced())));
        }
        if (!switches.derived().isEmpty()) {
            sources.addLast(new MapPropertySource(ApiDocsSwitches.DERIVED_PROPERTY_SOURCE,
                    new HashMap<String, Object>(switches.derived())));
        }
        ConfigurationPropertySources.attach(env);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"fastddd.web.knife4j.enhance", "knife4j.enable"})
    void resolvingAgainAfterTheResultWasInstalledShouldGiveTheSameResult(String enhancementKey) {
        // 配置类在开关装进环境之后再解析一次（要拿警告和关掉的入口）。框架压上去的 enhance = false 不能让这一回
        // 看不到使用者写的 true，否则「这个开关不起作用」的警告就没了。
        env.setProperty("fastddd.web.openapi.enabled", "false");
        env.setProperty(enhancementKey, "true");
        env.setProperty("fastddd.web.knife4j.production", "true");
        ApiDocsSwitches first = withKnife4j();

        install(first);

        assertThat(first.warnings()).hasSize(2);
        assertThat(first.enforced()).isNotEmpty();
        assertThat(withKnife4j()).isEqualTo(first);
    }

    @Test
    void anEnhancementSwitchedOnByTheFrameworkShouldNotCountAsWrittenByTheUserOnTheNextResolution() {
        env.setProperty("fastddd.web.knife4j.production", "true");
        ApiDocsSwitches first = withKnife4j();

        install(first);

        assertThat(first.derived()).containsEntry("fastddd.web.knife4j.enhance", "true");
        assertThat(withKnife4j()).isEqualTo(first);
    }

    @Test
    void aSwaggerUiSwitchedOffByTheFrameworkShouldNotHideTheUsersSwitchOnTheNextResolution() {
        env.setProperty("springdoc.api-docs.enabled", "false");
        env.setProperty("springdoc.swagger-ui.enabled", "true");
        ApiDocsSwitches first = withKnife4j();

        install(first);

        assertThat(first.warnings()).hasSize(1);
        assertThat(withKnife4j()).isEqualTo(first);
    }

    // ---------- 语言写成环境变量；knife4j 那一边的语言值 ----------

    /**
     * 界面语言直接写成环境变量，照 knife4j 的文档写（{@code KNIFE4J_SETTING_LANGUAGE=en-US}）：读得到，压成 knife4j 绑得上的写法，
     * 不提示。评审第四轮发现这里应用起不来：Spring Boot 读到的名字（就是这个环境变量的名字）被当成带点的写法又拿去问它，
     * 它对环境变量的名字直接抛异常。
     */
    @Test
    void theLanguageWrittenAsAnEnvironmentVariableShouldBeReadWithoutStoppingTheApplication() {
        setEnvironmentVariable("KNIFE4J_SETTING_LANGUAGE", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry("language", "en-US");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting.language", "EN"));
    }

    @Test
    void theLanguageInChineseWrittenAsAnEnvironmentVariableInAnyCaseShouldBeLeftAlone() {
        setEnvironmentVariable("knife4j_setting_language", "zh-CN");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry("language", "zh-CN");
        assertThat(switches.enforced()).isEmpty();
    }

    /** 两边写的语言不一样：矛盾里写的是 Spring Boot 读到的那个名字，也就是环境变量的名字。 */
    @Test
    void aConflictAboutTheLanguageWrittenAsAnEnvironmentVariableShouldNameTheVariable() {
        setEnvironmentVariable("KNIFE4J_SETTING_LANGUAGE", "en-US");
        env.setProperty("fastddd.web.knife4j.setting.language", "zh-CN");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.setting.language", "KNIFE4J_SETTING_LANGUAGE");
    }

    /**
     * 语言写在 knife4j 那一边、写的却不是 knife4j 有的两种：knife4j 自己绑不上（它的语言只有中文和英文），应用起不来。
     * 框架不能悄悄换成英文：和框架写法一样，启动失败。哪些值它绑不上，每一行先拿 Spring Boot 的 {@link Binder} 量一遍：
     * Spring Boot 哪一天认得别的写法了，这里会失败，框架不能还拦着。
     */
    @ParameterizedTest(name = "knife4j.setting.language = 「{0}」")
    @MethodSource
    void aLanguageKnife4jDoesNotHaveWrittenOnItsSideShouldFailStartup(String value) {
        env.setProperty("knife4j.setting.language", value);
        assertThatThrownBy(() -> Binder.get(env).bind("knife4j.setting", Bindable.of(Knife4jSetting.class)))
                .as("Spring Boot 绑定 knife4j 的界面设置时绑不上这种语言")
                .isInstanceOf(BindException.class);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("`knife4j.setting.language`")
                .contains("只能是 zh-CN 或 en-US，现在是「" + value + "」");
        assertThat(switches.settings()).doesNotContainKey(LANGUAGE);
        assertThat(switches.enforced()).isEmpty();
    }

    static Stream<String> aLanguageKnife4jDoesNotHaveWrittenOnItsSideShouldFailStartup() {
        return Stream.of("fr", "fr ", " zh", "cn", "Chinese", "en-GB", "zh");
    }

    /**
     * 语言的值认不认，照 Spring Boot 给 knife4j 绑定枚举时的规矩（knife4j 文档里的写法 {@code en-US} 另算：它绑不上，框架认，
     * 见 {@code ApiDocsSwitches.canonicalLanguage}）：Spring Boot 绑得上的框架都认，并且按它绑成的那种语言交给 knife4j。
     * Spring Boot 很宽松——首尾的空白不看，大小写不看，只比字母和数字——{@code zh-CN }（多一个空格）、{@code zh.cn}、
     * {@code E.N} 都绑得上。评审第五轮指出 {@code zh-CN } 被框架拦成了启动失败：1.1.3 上这样写的应用起得来，页面是中文。
     *
     * <p>每一行先拿 Spring Boot 的 {@link Binder} 在同一个环境上量一遍它绑成哪种语言，再断言框架的结果。
     */
    @ParameterizedTest(name = "knife4j.setting.language = 「{0}」")
    @MethodSource
    void aLanguageSpringBootBindsForKnife4jShouldBeAcceptedInThatLanguage(String value, String springBootBinds,
            String language, String writtenForKnife4j) {
        env.setProperty("knife4j.setting.language", value);
        assertThat(Binder.get(env).bind("knife4j.setting", Bindable.of(Knife4jSetting.class)).get().getLanguage().name())
                .as("Spring Boot 绑定 knife4j 的界面设置时绑成的语言")
                .isEqualTo(springBootBinds);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry(LANGUAGE, language);
        assertThat(switches.enforced()).containsEntry("knife4j.setting." + LANGUAGE, writtenForKnife4j);
    }

    /** 值，Spring Boot 把它绑成哪种语言，框架记下的语言，框架替使用者写给 knife4j 的写法（knife4j 绑得上的那个）。 */
    static Stream<Arguments> aLanguageSpringBootBindsForKnife4jShouldBeAcceptedInThatLanguage() {
        return Stream.of(
                arguments("zh-CN ", "ZH_CN", "zh-CN", "zh-CN"),
                arguments(" zh-CN", "ZH_CN", "zh-CN", "zh-CN"),
                arguments("\tzh-CN", "ZH_CN", "zh-CN", "zh-CN"),
                arguments("zh.cn", "ZH_CN", "zh-CN", "zh-CN"),
                arguments("zh cn", "ZH_CN", "zh-CN", "zh-CN"),
                arguments("ZH-CN", "ZH_CN", "zh-CN", "zh-CN"),
                arguments("E.N", "EN", "en-US", "EN"),
                arguments("EN ", "EN", "en-US", "EN"),
                arguments(" e-n", "EN", "en-US", "EN"));
    }

    /** 框架写法下是同一个规矩：Spring Boot 绑得上的写法都认，交给 knife4j 的是它绑得上的写法。 */
    @ParameterizedTest(name = "fastddd.web.knife4j.setting.language = 「{0}」")
    @MethodSource
    void aLanguageSpringBootBindsForKnife4jWrittenInTheFrameworkSpellingShouldReachKnife4j(String value,
            String springBootBinds, String language, String writtenForKnife4j) {
        env.setProperty("fastddd.web.knife4j.setting.language", value);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry(LANGUAGE, language);
        assertThat(switches.derived()).containsEntry("knife4j.setting." + LANGUAGE, writtenForKnife4j);
    }

    static Stream<Arguments> aLanguageSpringBootBindsForKnife4jWrittenInTheFrameworkSpellingShouldReachKnife4j() {
        return aLanguageSpringBootBindsForKnife4jShouldBeAcceptedInThatLanguage();
    }

    /**
     * knife4j 文档里的写法（{@code en-US}）Spring Boot 绑不上（见 {@code ApiDocsSwitches.canonicalLanguage}），框架认它；
     * 首尾的空白也照 Spring Boot 的规矩不看：{@code en-US }（多一个空格）不能因为多了一个空格就从「英文」变成「写错了」。
     * 每一行先拿 Spring Boot 的 {@link Binder} 量一遍：它确实绑不上，这是框架比 Spring Boot 多认的一条。两种写法下都一样。
     */
    @ParameterizedTest(name = "knife4j.setting.language = 「{0}」")
    @MethodSource
    void theLanguageKnife4jDocumentsShouldBeAcceptedHoweverItIsWritten(String value) {
        env.setProperty("knife4j.setting.language", value);
        assertThatThrownBy(() -> Binder.get(env).bind("knife4j.setting", Bindable.of(Knife4jSetting.class)))
                .as("Spring Boot 绑定 knife4j 的界面设置时绑不上这种写法")
                .isInstanceOf(BindException.class);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry(LANGUAGE, "en-US");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting." + LANGUAGE, "EN"));
    }

    static Stream<String> theLanguageKnife4jDocumentsShouldBeAcceptedHoweverItIsWritten() {
        return Stream.of("en-US", "en_US", "enus", "EN-us", "en-US ", " en_US", "\tenus");
    }

    /** 框架写法下是同一个规矩。 */
    @ParameterizedTest(name = "fastddd.web.knife4j.setting.language = 「{0}」")
    @MethodSource
    void theLanguageKnife4jDocumentsWrittenInTheFrameworkSpellingShouldReachKnife4j(String value) {
        env.setProperty("fastddd.web.knife4j.setting.language", value);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).containsEntry(LANGUAGE, "en-US");
        assertThat(switches.derived()).containsEntry("knife4j.setting." + LANGUAGE, "EN");
    }

    static Stream<String> theLanguageKnife4jDocumentsWrittenInTheFrameworkSpellingShouldReachKnife4j() {
        return theLanguageKnife4jDocumentsShouldBeAcceptedHoweverItIsWritten();
    }

    /**
     * Spring Boot 绑成哪种语言，框架是按枚举常量的名字认的（{@code ZH_CN}、{@code EN}，见 {@code ApiDocsSwitches.canonicalLanguage}）。
     * knife4j 哪一天多了一种语言，这里会失败：那时要决定框架认不认它，不能让新语言悄悄变成英文。
     */
    @Test
    void knife4jShouldStillHaveExactlyTheTwoLanguagesTheFrameworkKnows() {
        assertThat(Arrays.stream(OpenAPILanguageEnums.values()).map(Enum::name)).containsExactly("ZH_CN", "EN");
    }

    /** 两边写的是同一种语言、knife4j 那一边带着空格：不算矛盾。 */
    @Test
    void aLanguageWithWhitespaceAroundItOnKnife4jsSideDoesNotConflictWithTheFrameworkSpelling() {
        env.setProperty("knife4j.setting.language", "en ");
        env.setProperty("fastddd.web.knife4j.setting.language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).containsEntry(LANGUAGE, "en-US");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting.language", "EN"));
    }

    /** 带着空格也还是另一种语言：照旧是矛盾，两边写的是哪两处照旧说出来。 */
    @Test
    void aLanguageWithWhitespaceAroundItStillConflictsWithADifferentLanguageOnTheOtherSide() {
        env.setProperty("knife4j.setting.language", "en ");
        env.setProperty("fastddd.web.knife4j.setting.language", "zh-CN");

        shouldMentionBothKeys(withKnife4j(), "fastddd.web.knife4j.setting.language", "knife4j.setting.language");
    }

    @Test
    void aLanguageKnife4jDoesNotHaveWrittenAsAnEnvironmentVariableShouldFailStartupNamingTheVariable() {
        setEnvironmentVariable("KNIFE4J_SETTING_LANGUAGE", "fr");

        assertThat(withKnife4j().problems()).singleElement()
                .asString()
                .contains("`KNIFE4J_SETTING_LANGUAGE`")
                .contains("只能是 zh-CN 或 en-US，现在是「fr」");
    }

    /**
     * knife4j 那一边布尔设置项的值是空的（{@code knife4j.setting.enable-search=}）：框架不查它，留给 Spring Boot 说话——
     * 给 knife4j 绑定配置时读不了，应用起不来，不会悄悄按页面的默认值跑。评审第四轮核对的是这一点：哪一天 Spring Boot 不报错了，
     * 这里会失败，框架就得自己拦。
     */
    @Test
    void aBlankFlagOnKnife4jsSideStopsTheStartupWhenSpringBootBindsKnife4jsConfiguration() {
        env.setProperty("knife4j.setting.enable-search", "");
        install(withKnife4j());

        assertThatThrownBy(() -> Binder.get(env).bind("knife4j", Bindable.of(Knife4jProperties.class)))
                .hasMessageContaining("Failed to bind properties under 'knife4j.setting.enable-search' to boolean");
    }

    /**
     * 语言在 knife4j 里是枚举，Spring Boot 把空的枚举值当成没写：绑定 knife4j 的界面设置时读不到它，knife4j 用它页面的默认语言。
     * 框架「空的语言不算配置」照的是它。哪一天 Spring Boot 不这样绑定了，这里会失败。
     */
    @Test
    void aBlankLanguageIsNotBoundWhenSpringBootBindsKnife4jsConfiguration() {
        env.setProperty("knife4j.setting.language", "");

        assertThat(Binder.get(env).bind("knife4j.setting", Bindable.of(Knife4jSetting.class)).isBound())
                .as("空的语言 Spring Boot 绑不到")
                .isFalse();
        assertThat(new Knife4jSetting().getLanguage().name()).isEqualTo("ZH_CN");

        env.setProperty("knife4j.setting.language", "zh-CN");

        assertThat(Binder.get(env).bind("knife4j.setting", Bindable.of(Knife4jSetting.class)).isBound()).isTrue();
    }

    /**
     * knife4j 那一边语言的值是空的（配置模板渲染出来的空值就是这样）：不算配置，knife4j 用它页面的默认语言，提示一次。
     * 按写错了报（启动失败）的话，模板里留着空值的应用升级以后起不来，而 1.1.3 上它是起得来的。
     */
    @ParameterizedTest(name = "knife4j.setting.language = 「{0}」")
    @ValueSource(strings = {"", " "})
    void aBlankLanguageOnKnife4jsSideCountsAsNotConfiguredAndIsReported(String value) {
        env.setProperty("knife4j.setting.language", value);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.enforced()).isEmpty();
        assertThat(switches.warnings()).singleElement()
                .asString()
                .contains("`knife4j.setting.language` 的值是空的");
    }

    /** 两边都写了语言、knife4j 那一边是空的：Spring Boot 不读它，不算矛盾，用框架这一边的。 */
    @Test
    void aBlankLanguageOnKnife4jsSideDoesNotConflictWithTheFrameworkSpelling() {
        env.setProperty("knife4j.setting.language", "");
        env.setProperty("fastddd.web.knife4j.setting.language", "zh-CN");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.derived()).containsEntry("knife4j.setting.language", "zh-CN");
    }

    /** 框架写法下也一样：空的语言不算配置，只提示，不算写错。两种写法是同一个设置的两个名字。 */
    @ParameterizedTest(name = "fastddd.web.knife4j.setting.language = 「{0}」")
    @ValueSource(strings = {"", " "})
    void aBlankLanguageInTheFrameworkSpellingCountsAsNotConfiguredAndIsReported(String value) {
        env.setProperty("fastddd.web.knife4j.setting.language", value);

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.derived()).isEmpty();
        assertThat(switches.warnings()).singleElement()
                .asString()
                .contains("`fastddd.web.knife4j.setting.language` 的值是空的");
    }

    /** 两边都写了语言、框架这一边是空的：不算矛盾，用 knife4j 那一边的。 */
    @Test
    void aBlankLanguageInTheFrameworkSpellingDoesNotConflictWithKnife4jsSide() {
        env.setProperty("fastddd.web.knife4j.setting.language", "");
        env.setProperty("knife4j.setting.language", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).isEmpty();
        assertThat(switches.settings()).containsEntry("language", "en-US");
        assertThat(switches.enforced()).containsExactly(Map.entry("knife4j.setting.language", "EN"));
    }

    /** 「空值按没配置」只对语言：布尔项是基本类型，Spring Boot 绑不上空值，框架写法下照旧按写错了报。 */
    @Test
    void aBlankFlagInTheFrameworkSpellingIsStillAWrongValue() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search", "");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).singleElement()
                .asString()
                .contains("`fastddd.web.knife4j.setting.enable-search`")
                .contains("值只能是 true 或 false，现在是「」");
        assertThat(switches.warnings()).isEmpty();
        assertThat(switches.settings()).isEmpty();
    }

    /** 提示里建议改成框架写法的界面设置项、而总开关又关着时多说的那一句：照着改了也不生效，要先知道。 */
    private static final String GROUP_SWITCH_NOTE =
            "界面设置的总开关（`fastddd.web.knife4j.setting.enable`）关着，框架写法的界面设置项不生效";

    /**
     * 界面设置的总开关关着时框架这边的设置项不参与，但配置文件里用环境变量的写法写了它们的还是要提示，名字读不到的环境变量
     * 也一样：不然哪一天把总开关打开，这几处写法悄悄不生效。提示靠「读过哪些配置」来找它想写的是哪一项。
     *
     * <p>提示里建议改成的那一个是框架写法的设置项，总开关关着时它不生效：照着改了也没有动静。所以提示里要说清楚
     * （评审第五轮指出），并给出两条走得通的路。
     */
    @Test
    void withTheSettingsGroupSwitchedOffAFrameworkSideSettingSpelledLikeAnEnvironmentVariableInAPropertiesFileIsStillReported() {
        env.setProperty("fastddd.web.knife4j.setting.enable", "false");
        env.setProperty("FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE", "en-US");

        assertThat(withKnife4j().warnings()).singleElement()
                .asString()
                .contains("用了环境变量的写法（`FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE`）")
                .contains("`FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE` 改成 `fastddd.web.knife4j.setting.language`")
                .contains(GROUP_SWITCH_NOTE)
                .contains("把总开关打开")
                .contains("knife4j 自己的写法（`knife4j.setting.` 加上设置项的名字）");
    }

    @Test
    void withTheSettingsGroupSwitchedOffAnUnreadableEnvironmentVariableNameForAFrameworkSideSettingIsStillReported() {
        env.setProperty("fastddd.web.knife4j.setting.enable", "false");
        setEnvironmentVariable("FASTDDD_WEB_KNIFE4J_SETTING__ENABLE_SEARCH", "false");

        assertThat(withKnife4j().warnings()).singleElement()
                .asString()
                .contains("Spring Boot 读不到（`FASTDDD_WEB_KNIFE4J_SETTING__ENABLE_SEARCH`）")
                .contains("`FASTDDD_WEB_KNIFE4J_SETTING__ENABLE_SEARCH` 改成 `FASTDDD_WEB_KNIFE4J_SETTING_ENABLE_SEARCH`")
                .contains(GROUP_SWITCH_NOTE);
    }

    /** 总开关关着只管框架写法的界面设置项：knife4j 写法的开关照常生效，提示里不说总开关。 */
    @Test
    void withTheSettingsGroupSwitchedOffAWarningAboutAKnife4jSideSettingDoesNotMentionTheGroupSwitch() {
        env.setProperty("fastddd.web.knife4j.setting.enable", "false");
        env.setProperty("KNIFE4J_ENABLE", "true");

        assertThat(withKnife4j().warnings()).singleElement()
                .asString()
                .contains("`KNIFE4J_ENABLE` 改成 `knife4j.enable`")
                .doesNotContain("总开关");
    }

    /** 总开关开着（不配就是开着）时，同样的两条提示里不说总开关：框架写法的设置项是生效的。 */
    @Test
    void withTheSettingsGroupSwitchedOnTheSameWarningsDoNotMentionTheGroupSwitch() {
        setEnvironmentVariable("FASTDDD_WEB_KNIFE4J_SETTING__ENABLE_SEARCH", "false");
        env.setProperty("FASTDDD_WEB_KNIFE4J_SETTING_LANGUAGE", "en-US");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(2)
                .anyMatch(warning -> warning.contains("用了环境变量的写法"))
                .anyMatch(warning -> warning.contains("Spring Boot 读不到"));
        assertThat(switches.warnings()).noneMatch(warning -> warning.contains("总开关"));
    }

    // ---------- 环境变量里写错的名字不分大小写 ----------

    /**
     * Spring Boot 读环境变量时名字不分大小写，写错的名字也一样认：少认一种写法，写成那种的就没有人提示。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Knife4j_Setting_Enabel_Search", "knife4j_setting_enabel_search"})
    void aSettingNameWrittenWrongInAnEnvironmentVariableIsReportedHoweverItIsCased(String name) {
        setEnvironmentVariable(name, "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`" + name + "` 不是 knife4j 的界面设置项")
                .contains("enable-search");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Fastddd_Web_Knife4j_Setting_Enable_Serach", "fastddd_web_knife4j_setting_enable_serach"})
    void aFrameworkSideSettingNameWrittenWrongInAnEnvironmentVariableIsReportedHoweverItIsCased(String name) {
        setEnvironmentVariable(name, "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("`" + name + "` 不是 knife4j 的界面设置项")
                .contains("enable-search");
    }

    // ---------- 界面设置项写成了列表 ----------

    /**
     * 界面设置项都是单个值。写成一个列表（YAML 里一项下面缩进几行）时 Spring Boot 绑定 knife4j 的配置读不到，knife4j 也不报错。
     * 提示时说清楚是写成了列表，不说成名字写错了。
     */
    @Test
    void aSettingWrittenAsAListOnKnife4jsSideIsReportedAsAListAndDoesNotSwitchTheEnhancementOn() {
        env.setProperty("knife4j.setting.enable-search[0]", "true");
        env.setProperty("knife4j.setting.enable-search[1]", "false");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.settings()).isEmpty();
        assertThat(switches.enhancementEnabled()).isFalse();
        assertThat(switches.warnings()).hasSize(1);
        assertThat(switches.warnings().get(0))
                .contains("`knife4j.setting.enable-search` 写成了一个列表")
                .doesNotContain("不是 knife4j 的界面设置项");
    }

    @Test
    void aSettingWrittenAsAListInTheFrameworkSpellingShouldFailStartupSayingItIsAList() {
        env.setProperty("fastddd.web.knife4j.setting.enable-search[0]", "true");

        ApiDocsSwitches switches = withKnife4j();

        assertThat(switches.problems()).hasSize(1);
        assertThat(switches.problems().get(0))
                .contains("`fastddd.web.knife4j.setting.enable-search` 写成了一个列表")
                .doesNotContain("不是 knife4j 的界面设置项");
    }

    /** 属性文件里写不出列表，只有带序号的写法；写法是环境变量的那种时也按列表提示，不提示成「写在配置文件里」。 */
    @Test
    void aSettingSpelledLikeAnEnvironmentVariableInAPropertiesFileAndWrittenAsAListIsReportedAsAList() {
        env.setProperty("knife4j_setting_enable_search[0]", "true");

        assertThat(withKnife4j().warnings()).singleElement()
                .asString()
                .contains("`knife4j_setting_enable_search` 写成了一个列表")
                .doesNotContain("不是 knife4j 的界面设置项");
    }

    @Test
    void aMisspelledSettingWrittenAsAListIsStillReportedAsAMisspelledName() {
        env.setProperty("knife4j.setting.enable-serach[0]", "true");

        assertThat(withKnife4j().warnings()).singleElement()
                .asString()
                .contains("`knife4j.setting.enable-serach[0]` 不是 knife4j 的界面设置项")
                .doesNotContain("写成了一个列表");
    }

    // ---------- 「Spring Boot 读得到这个名字吗」只拿来写提示 ----------

    /** 拿去问的名字不是带点的写法时（比如哪一天又把环境变量的名字传了进来）答「读得到」：它只用来写提示，不能让应用起不来。 */
    @Test
    void askingSpringBootAboutANameThatIsNotADottedSpellingAnswersReadableInsteadOfFailing() {
        SystemEnvironmentPropertySource source =
                new SystemEnvironmentPropertySource(ENVIRONMENT_VARIABLES, Map.of("KNIFE4J_SETTING_LANGUAGE", ""));

        assertThat(ApiDocsSwitches.springBootReadsTheName(source, "KNIFE4J_SETTING_LANGUAGE", "KNIFE4J_SETTING_LANGUAGE"))
                .isTrue();
    }
}
