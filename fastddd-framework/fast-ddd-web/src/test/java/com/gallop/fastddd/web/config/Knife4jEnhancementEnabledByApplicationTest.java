package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 增强模式由应用自己配置类上的 {@code @EnableKnife4j} 引入时（框架的 knife4j 配置已关掉）。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, UserKnife4jCustomizers.EnabledByApplication.class}, properties = {
        "fastddd.web.knife4j.enabled=false",
        "knife4j.enable=true",
        "knife4j.setting.enable-footer-custom=true",
        "knife4j.setting.footer-custom-content=enabled-by-application"})
@AutoConfigureMockMvc
class Knife4jEnhancementEnabledByApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentsShouldBeServedWithTheEnhancementSettings() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs");
        JsonNode frameworkGroup = document(mockMvc, "/v3/api-docs/fastddd-framework");

        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText()).isEqualTo("enabled-by-application");
        assertThat(frameworkGroup.at("/x-openapi/x-setting/footerCustomContent").asText()).isEqualTo("enabled-by-application");
    }
}
