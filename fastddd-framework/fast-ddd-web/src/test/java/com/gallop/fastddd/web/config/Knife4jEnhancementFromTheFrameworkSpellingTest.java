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
 * 规则 1：增强功能和界面设置只写框架的写法（{@code fastddd.web.knife4j.*}），不写 {@code knife4j.enable} 和
 * {@code knife4j.setting.*}。以前这些配置不起作用；现在增强打开，设置进入文档，没配的各项保持 knife4j 页面的默认值。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.knife4j.enhance=true",
        "fastddd.web.knife4j.setting.language=en-US",
        "fastddd.web.knife4j.setting.enable-footer-custom=true",
        "fastddd.web.knife4j.setting.footer-custom-content=written-on-the-framework-side",
        "fastddd.web.knife4j.setting.enable-search=false"})
@AutoConfigureMockMvc
class Knife4jEnhancementFromTheFrameworkSpellingTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    private JsonNode settings() throws Exception {
        return document(mockMvc, "/v3/api-docs/default").at("/x-openapi/x-setting");
    }

    @Test
    void theFrameworkSpellingShouldSwitchTheEnhancementOn() {
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(properties.isEnhance()).isTrue();
    }

    @Test
    void theSettingsShouldReachTheDocument() throws Exception {
        JsonNode settings = settings();

        assertThat(settings.path("language").asText()).isEqualTo("en-US");
        assertThat(settings.path("enableFooterCustom").asBoolean()).isTrue();
        assertThat(settings.path("footerCustomContent").asText()).isEqualTo("written-on-the-framework-side");
        assertThat(settings.path("enableSearch").asBoolean()).isFalse();
    }

    @Test
    void theSettingsNotConfiguredShouldKeepThePageDefaults() throws Exception {
        JsonNode settings = settings();

        for (String on : List.of("enableDebug", "enableSwaggerModels", "enableDocumentManage", "enableGroup",
                "enableOpenApi", "enableResponseCode", "enableAfterScript", "enableRequestCache")) {
            assertThat(settings.path(on).asBoolean(false)).as(on + " 默认开着，没配就还是开着").isTrue();
        }
        for (String off : List.of("enableVersion", "enableHost", "enableFilterMultipartApis",
                "enableReloadCacheParameter", "enableHomeCustom")) {
            assertThat(settings.path(off).asBoolean(true)).as(off + " 默认关着，没配就还是关着").isFalse();
        }
    }

    @Test
    void thePropertiesBeanShouldShowTheEffectiveValues() {
        assertThat(properties.getSetting().getLanguage()).isEqualTo("en-US");
        assertThat(properties.getSetting().getFooterCustomContent()).isEqualTo("written-on-the-framework-side");
        assertThat(properties.getSetting().isEnableSearch()).isFalse();
    }
}
