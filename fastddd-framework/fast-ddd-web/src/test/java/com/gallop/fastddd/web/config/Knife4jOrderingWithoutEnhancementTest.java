package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
import com.example.project.web.ordered.OrderedControllers;
import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.tag;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 增强模式关着，但应用自己声明了 {@code Knife4jOpenApiCustomizer} Bean：knife4j 的原实现只要运行到
 * {@code customise} 就出错，和增强开没开无关。替换后的对象在增强关着时只给 tag 排序，不写增强设置。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class,
        UserKnife4jCustomizers.DisabledWithOwnProperties.class,
        OrderedControllers.FirstController.class,
        OrderedControllers.SecondController.class,
        OrderedControllers.PlainController.class,
        OrderedControllers.InterfaceTaggedController.class}, properties = {
        "springdoc.group-configs[0].group=ordered",
        "springdoc.group-configs[0].paths-to-match=/ordered/**",
        "springdoc.group-configs[0].packages-to-scan=com.example.project.web.ordered"})
@AutoConfigureMockMvc
class Knife4jOrderingWithoutEnhancementTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void tagsShouldBeOrderedEvenWhenTheEnhancementIsOff() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs/ordered");

        assertThat(tag(document.get("tags"), "ordered-first").path("x-order").asInt()).isEqualTo(1);
        assertThat(tag(document.get("tags"), "ordered-plain").has("x-order")).isFalse();
    }

    @Test
    void theEnhancementSettingsShouldNotBeWrittenWhenTheEnhancementIsOff() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs/ordered").has("x-openapi"))
                .as("knife4j.enable 没开时，不写 x-openapi")
                .isFalse();
    }
}
