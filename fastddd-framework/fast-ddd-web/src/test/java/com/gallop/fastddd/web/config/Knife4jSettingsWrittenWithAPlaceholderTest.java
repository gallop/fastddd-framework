package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 界面设置的值写成占位符（{@code enable-search: ${DOC_SEARCH:false}}），按环境覆盖用的常见写法。Spring Boot 绑定 knife4j
 * 的配置时读到的是解析以后的值，框架看到的必须是同一个：增强自动打开，设置进入文档。拿占位符的字面去对「Spring Boot
 * 读到的是哪一处写法」会对不上，设置就被悄悄丢了。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "knife4j.setting.language=${DOC_LANGUAGE:en-US}",
        "knife4j.setting.enable-search=${DOC_SEARCH:false}",
        "fastddd.web.knife4j.setting.enable-footer-custom=${DOC_FOOTER:true}"})
@AutoConfigureMockMvc
class Knife4jSettingsWrittenWithAPlaceholderTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void thePlaceholderValuesShouldSwitchTheEnhancementOnAndReachTheDocument() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(environment.getProperty("knife4j.setting.language")).isEqualTo("EN");
        assertThat(settings.path("language").asText()).isEqualTo("en-US");
        assertThat(settings.path("enableSearch").asBoolean()).isFalse();
        assertThat(settings.path("enableFooterCustom").asBoolean()).isTrue();
    }
}
