package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jSetting;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.tags.Tag;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SpringDocConfigProperties.GroupConfig;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Knife4jOpenApiCustomizerCompatPostProcessor} 的替换规则：只在 knife4j 自己的实现确实跑不通时才介入，
 * 介入时只换 knife4j 自己那个类的实例，换的时候沿用原对象手里的两份配置。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jOpenApiCustomizerCompatPostProcessorTest {

    private final Knife4jOpenApiCustomizerCompatPostProcessor postProcessor =
            new Knife4jOpenApiCustomizerCompatPostProcessor();

    @Test
    void anInstanceOfTheExactKnife4jClassShouldBeReplacedByOneBuiltOnTheSameConfiguration() {
        Knife4jProperties knife4jProperties = new Knife4jProperties();
        knife4jProperties.setEnable(true);
        Knife4jSetting setting = new Knife4jSetting();
        knife4jProperties.setSetting(setting);
        SpringDocConfigProperties springDocConfigProperties = new SpringDocConfigProperties();
        GroupConfig group = new GroupConfig();
        group.setGroup("ordered");
        group.setPackagesToScan(List.of("com.example.project.web.ordered"));
        springDocConfigProperties.addGroupConfig(group);

        Object processed = postProcessor.postProcessAfterInitialization(
                new Knife4jOpenApiCustomizer(knife4jProperties, springDocConfigProperties), "knife4jOpenApiCustomizer");

        assertThat(processed).isInstanceOf(Knife4jOpenApiCustomizerCompat.class);
        OpenAPI openAPI = new OpenAPI().tags(new ArrayList<>(List.of(new Tag().name("ordered-first"))));
        ((GlobalOpenApiCustomizer) processed).customise(openAPI);

        assertThat(knife4jExtensionOf(openAPI).get("x-setting"))
                .as("替换后的对象要沿用原对象手里的 knife4j 配置")
                .isSameAs(setting);
        assertThat(openAPI.getTags().get(0).getExtensions().get("x-order"))
                .as("替换后的对象要沿用原对象手里的 springdoc 配置")
                .isEqualTo(1);
    }

    @Test
    void theKnife4jOriginalShouldBeLeftAloneWhenItRunsFineOnTheSpringdocVersionInUse() {
        Knife4jOpenApiCustomizer knife4jOwn = new Knife4jOpenApiCustomizer(new Knife4jProperties(), new SpringDocConfigProperties());

        Object processed = new Knife4jOpenApiCustomizerCompatPostProcessor(false)
                .postProcessAfterInitialization(knife4jOwn, "knife4jOpenApiCustomizer");

        assertThat(processed)
                .as("knife4j 自己的实现能跑的时候不动它")
                .isSameAs(knife4jOwn);
    }

    @Test
    void theKnife4jOriginalShouldCountAsBrokenOnlyWhenSpringdocDoesNotReturnAList() {
        assertThat(Knife4jOpenApiCustomizerCompatPostProcessor.knife4jOriginalIsBroken(SpringDocConfigProperties.class))
                .as("springdoc 2.8 的 getGroupConfigs() 返回 Set")
                .isTrue();
        assertThat(Knife4jOpenApiCustomizerCompatPostProcessor.knife4jOriginalIsBroken(SpringDocReturningSet.class))
                .isTrue();
        assertThat(Knife4jOpenApiCustomizerCompatPostProcessor.knife4jOriginalIsBroken(SpringDocReturningList.class))
                .as("springdoc 2.3 的 getGroupConfigs() 返回 List，knife4j 4.5.0 就是按它编译的")
                .isFalse();
        assertThat(Knife4jOpenApiCustomizerCompatPostProcessor.knife4jOriginalIsBroken(SpringDocWithoutGroups.class))
                .isTrue();
    }

    @Test
    void configurationFieldsOfShouldReturnTheTwoConfigurationFieldsOfTheKnife4jClass() {
        Field[] fields = Knife4jOpenApiCustomizerCompatPostProcessor.configurationFieldsOf(Knife4jOpenApiCustomizer.class);

        assertThat(fields).extracting(Field::getType)
                .containsExactly(Knife4jProperties.class, SpringDocConfigProperties.class);
    }

    @Test
    void anUnexpectedKnife4jLayoutShouldFailWithTheVersionToUseAndTheWayOut() {
        assertThatThrownBy(() -> Knife4jOpenApiCustomizerCompatPostProcessor.configurationFieldsOf(NoCandidate.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("4.5.0")
                .hasMessageContaining("fastddd.web.knife4j.compatibility-layer=false")
                .hasMessageContaining(NoCandidate.class.getName());
    }

    @Test
    void anythingElseShouldBeReturnedUnchanged() {
        Object subclass = new UserKnife4jCustomizers.UserSubclassCustomizer(
                new Knife4jProperties(), new SpringDocConfigProperties());
        String notACustomizer = "not a customizer";

        assertThat(postProcessor.postProcessAfterInitialization(subclass, "userSubclassCustomizer")).isSameAs(subclass);
        assertThat(postProcessor.postProcessAfterInitialization(notACustomizer, "other")).isSameAs(notACustomizer);
    }

    @Test
    void instanceFieldOfShouldFindTheOnlyNonStaticFieldOfTheType() {
        Field field = Knife4jOpenApiCustomizerCompatPostProcessor.instanceFieldOf(OneCandidate.class, Knife4jProperties.class);

        assertThat(field.getName()).isEqualTo("configuration");
    }

    @Test
    void instanceFieldOfShouldFailWhenThereIsNoSuchField() {
        assertThatThrownBy(() ->
                Knife4jOpenApiCustomizerCompatPostProcessor.instanceFieldOf(NoCandidate.class, Knife4jProperties.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(Knife4jProperties.class.getName())
                .hasMessageContaining(NoCandidate.class.getName());
    }

    @Test
    void instanceFieldOfShouldFailWhenThereIsMoreThanOne() {
        assertThatThrownBy(() ->
                Knife4jOpenApiCustomizerCompatPostProcessor.instanceFieldOf(TwoCandidates.class, Knife4jProperties.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(TwoCandidates.class.getName());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> knife4jExtensionOf(OpenAPI openAPI) {
        return (Map<String, Object>) openAPI.getExtensions().get("x-openapi");
    }

    @SuppressWarnings("unused")
    static class OneCandidate {
        static Knife4jProperties cached;
        private final String unrelated = "not the configuration";
        final Knife4jProperties configuration = new Knife4jProperties();
        String other;
    }

    static class NoCandidate {
        Knife4jSetting setting;
    }

    static class TwoCandidates {
        Knife4jProperties first;
        Knife4jProperties second;
    }

    static class SpringDocReturningList {
        public List<GroupConfig> getGroupConfigs() {
            return null;
        }
    }

    static class SpringDocReturningSet {
        public java.util.Set<GroupConfig> getGroupConfigs() {
            return null;
        }
    }

    static class SpringDocWithoutGroups {
    }
}
