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
 * 界面设置的总开关（{@code fastddd.web.knife4j.setting.enable=true}）自己不是界面设置项。1.1.3 的 openapi profile
 * 里 knife4j 那一段原样搬过来，应用要能启动，设置照常进入文档。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.knife4j.enabled=true",
        "fastddd.web.knife4j.enhance=true",
        "fastddd.web.knife4j.production=false",
        "fastddd.web.knife4j.basic.enable=false",
        "fastddd.web.knife4j.setting.enable=true",
        "fastddd.web.knife4j.setting.language=zh-CN",
        "fastddd.web.knife4j.setting.enable-search=true",
        "fastddd.web.knife4j.setting.enable-footer=false",
        "fastddd.web.knife4j.setting.enable-footer-custom=true",
        "fastddd.web.knife4j.setting.footer-custom-content=Copyright FastDDD Contributors",
        "fastddd.web.knife4j.setting.enable-dynamic-parameter=true",
        "fastddd.web.knife4j.setting.enable-debug=true",
        "fastddd.web.knife4j.setting.enable-open-api=true",
        "fastddd.web.knife4j.setting.enable-group=true"})
@AutoConfigureMockMvc
class Knife4jSettingsGroupSwitchedOnTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void theSettingsShouldReachTheDocumentAsConfigured() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        assertThat(settings.path("language").asText()).isEqualTo("zh-CN");
        assertThat(settings.path("enableFooter").asBoolean()).isFalse();
        assertThat(settings.path("enableFooterCustom").asBoolean()).isTrue();
        assertThat(settings.path("enableSearch").asBoolean()).isTrue();
        assertThat(properties.getSetting().isEnable()).isTrue();
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
    }
}
