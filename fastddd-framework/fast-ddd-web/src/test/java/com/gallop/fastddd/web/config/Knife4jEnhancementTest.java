package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * knife4j 增强模式（{@code knife4j.enable=true}）下接口文档要能打开，并且带上增强所需的扩展。
 *
 * <p>knife4j 4.5.0 的 {@code Knife4jOpenApiCustomizer} 是按 springdoc 2.3 编译的，在 springdoc 2.8 下
 * 一调用就抛 {@code NoSuchMethodError}，所有文档地址都是 500。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "knife4j.enable=true",
        "knife4j.setting.enable-footer-custom=true",
        "knife4j.setting.footer-custom-content=enhancement-on"})
@AutoConfigureMockMvc
class Knife4jEnhancementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void documentShouldCarryTheEnhancementSettings() throws Exception {
        JsonNode document = ApiDocuments.document(mockMvc, "/v3/api-docs");

        assertThat(document.at("/x-openapi/x-setting/enableFooterCustom").asBoolean())
                .as("knife4j.setting.* 要写进文档的 x-openapi.x-setting")
                .isTrue();
        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText())
                .isEqualTo("enhancement-on");
        assertThat(document.at("/x-openapi/x-markdownFiles").isArray()).isTrue();
    }

    @Test
    void everyFrameworkGroupShouldBeServed() throws Exception {
        for (String group : List.of("default", "fastddd-framework", "business-api")) {
            assertThat(ApiDocuments.document(mockMvc, "/v3/api-docs/" + group).at("/x-openapi/x-setting/footerCustomContent").asText())
                    .as(group + " 分组的文档")
                    .isEqualTo("enhancement-on");
        }
    }

    @Test
    void yamlAndPageConfigShouldBeServed() throws Exception {
        mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk());
    }

    @Test
    void noInstanceCompatibleOnlyWithSpringdoc23ShouldBeLeftInTheContext() {
        assertThat(applicationContext.getBeansOfType(GlobalOpenApiCustomizer.class).values())
                .as("knife4j 4.5.0 自己的 Knife4jOpenApiCustomizer 在 springdoc 2.8 下不能运行，应全部被替换")
                .extracting(Object::getClass)
                .doesNotContain(Knife4jOpenApiCustomizer.class);
    }
}
