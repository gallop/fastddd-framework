package com.gallop.fastddd.web.config;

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
 * 增强模式的排序功能：控制器上的 {@code @ApiSupport(order = …)} 要变成文档里对应 tag 的 {@code x-order}，
 * knife4j 页面按它给 tag 排序。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class,
        OrderedControllers.FirstController.class,
        OrderedControllers.SecondController.class,
        OrderedControllers.PlainController.class,
        OrderedControllers.InterfaceTaggedController.class}, properties = {
        "knife4j.enable=true",
        "springdoc.group-configs[0].group=ordered",
        "springdoc.group-configs[0].paths-to-match=/ordered/**",
        "springdoc.group-configs[0].packages-to-scan=com.example.project.web.ordered"})
@AutoConfigureMockMvc
class Knife4jApiSupportOrderTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void tagsOfControllersWithApiSupportShouldCarryTheirOrder() throws Exception {
        JsonNode tags = document(mockMvc, "/v3/api-docs/ordered").get("tags");

        assertThat(tag(tags, "ordered-first").path("x-order").asInt()).isEqualTo(1);
        assertThat(tag(tags, "ordered-second").path("x-order").asInt()).isEqualTo(2);
        assertThat(tag(tags, "ordered-via-interface").path("x-order").asInt())
                .as("@Tag 写在接口上时，排序要落在接口声明的那个 tag 上")
                .isEqualTo(3);
    }

    @Test
    void tagsOfControllersWithoutApiSupportShouldNotGetAnOrder() throws Exception {
        JsonNode tags = document(mockMvc, "/v3/api-docs/ordered").get("tags");

        assertThat(tag(tags, "ordered-plain").has("x-order")).isFalse();
    }
}
