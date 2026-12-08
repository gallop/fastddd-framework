package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.spring.configuration.Knife4jProperties;
import com.github.xiaoymin.knife4j.spring.configuration.Knife4jSetting;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.tags.Tag;
import org.junit.jupiter.api.Test;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SpringDocConfigProperties.GroupConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Knife4jOpenApiCustomizerCompat#customise} 和 knife4j 4.5.0 的行为一致：增强开着时写
 * {@code x-openapi}；tag 的 {@code x-order} 和增强开没开无关，只看分组有没有配置要扫描的包。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jOpenApiCustomizerCompatTest {

    @Test
    void shouldWriteTheEnhancementSettingsIntoTheDocumentWhenEnabled() {
        Knife4jProperties knife4jProperties = new Knife4jProperties();
        Knife4jSetting setting = new Knife4jSetting();
        knife4jProperties.setEnable(true);
        knife4jProperties.setSetting(setting);
        OpenAPI openAPI = new OpenAPI();

        new Knife4jOpenApiCustomizerCompat(knife4jProperties, new SpringDocConfigProperties()).customise(openAPI);

        assertThat(knife4jExtensionOf(openAPI).get("x-setting")).isSameAs(setting);
        assertThat(knife4jExtensionOf(openAPI).get("x-markdownFiles")).isEqualTo(List.of());
    }

    @Test
    void shouldOrderTagsEvenWhenTheEnhancementIsOff() {
        Knife4jProperties knife4jProperties = new Knife4jProperties();
        knife4jProperties.setEnable(false);
        OpenAPI openAPI = openApiWithTags("ordered-first", "ordered-plain");

        new Knife4jOpenApiCustomizerCompat(knife4jProperties, scanningTheFixturePackage()).customise(openAPI);

        assertThat(openAPI.getExtensions()).as("增强关着时不写 x-openapi").isNull();
        assertThat(orderOf(openAPI, "ordered-first")).isEqualTo(1);
        assertThat(orderOf(openAPI, "ordered-plain")).isNull();
    }

    @Test
    void shouldLeaveTagsAloneWhenNoGroupScansPackages() {
        Knife4jProperties knife4jProperties = new Knife4jProperties();
        OpenAPI openAPI = openApiWithTags("ordered-first");

        new Knife4jOpenApiCustomizerCompat(knife4jProperties, new SpringDocConfigProperties()).customise(openAPI);

        assertThat(orderOf(openAPI, "ordered-first")).isNull();
    }

    @Test
    void shouldLeaveTagsAloneWhenTheScannedPackageHasNoControllerWithApiSupport() {
        OpenAPI openAPI = openApiWithTags("ordered-first");
        SpringDocConfigProperties springDocConfigProperties = new SpringDocConfigProperties();
        GroupConfig group = new GroupConfig();
        group.setGroup("framework");
        group.setPackagesToScan(List.of("com.gallop.fastddd.web.openapi"));
        springDocConfigProperties.addGroupConfig(group);

        new Knife4jOpenApiCustomizerCompat(new Knife4jProperties(), springDocConfigProperties).customise(openAPI);

        assertThat(orderOf(openAPI, "ordered-first")).isNull();
    }

    /** knife4j 写在文档顶层的扩展：{@code x-openapi.x-setting}、{@code x-openapi.x-markdownFiles}。 */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> knife4jExtensionOf(OpenAPI openAPI) {
        return (Map<String, Object>) openAPI.getExtensions().get("x-openapi");
    }

    private static SpringDocConfigProperties scanningTheFixturePackage() {
        SpringDocConfigProperties springDocConfigProperties = new SpringDocConfigProperties();
        GroupConfig group = new GroupConfig();
        group.setGroup("ordered");
        group.setPackagesToScan(List.of("com.example.project.web.ordered"));
        springDocConfigProperties.addGroupConfig(group);
        return springDocConfigProperties;
    }

    private static OpenAPI openApiWithTags(String... names) {
        List<Tag> tags = new ArrayList<>();
        for (String name : names) {
            tags.add(new Tag().name(name));
        }
        return new OpenAPI().tags(tags);
    }

    private static Object orderOf(OpenAPI openAPI, String tagName) {
        Tag tag = openAPI.getTags().stream()
                .filter(candidate -> tagName.equals(candidate.getName()))
                .findFirst()
                .orElseThrow();
        return tag.getExtensions() == null ? null : tag.getExtensions().get("x-order");
    }
}
