package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 2：配了界面设置（knife4j 自己的写法），没写增强开关。增强自动打开，设置进入文档，
 * 没配的各项按 knife4j 页面的默认值生效。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "knife4j.setting.enable-version=true")
@AutoConfigureMockMvc
class Knife4jEnhancementSwitchedOnByASettingTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void theSettingShouldSwitchTheEnhancementOnByItself() {
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(properties.isEnhance()).isTrue();
    }

    @Test
    void theConfiguredSettingShouldReachTheDocumentAndTheRestShouldKeepThePageDefaults() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        assertThat(settings.path("enableVersion").asBoolean()).isTrue();
        for (String on : List.of("enableSearch", "enableDebug", "enableDocumentManage", "enableSwaggerModels")) {
            assertThat(settings.path(on).asBoolean(false)).as(on + " 默认开着，没配就还是开着").isTrue();
        }
    }
}
