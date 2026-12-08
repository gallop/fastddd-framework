package com.gallop.fastddd.web.config;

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
 * 规则 1：界面设置的总开关（{@code fastddd.web.knife4j.setting.enable=false}）关着时，框架写法的设置项不参与：
 * 不生效，也不和 knife4j 写法的设置比对。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "knife4j.enable=true",
        "fastddd.web.knife4j.setting.enable=false",
        "fastddd.web.knife4j.setting.enable-search=false"})
@AutoConfigureMockMvc
class Knife4jSettingsGroupSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void theFrameworkSettingsShouldNotBeApplied() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        // 没有任何界面设置时文档里没有 x-setting，页面按它自己的默认值工作；有设置对象时，里面没有关掉搜索
        assertThat(settings.isMissingNode() || settings.isNull() || settings.path("enableSearch").asBoolean(false))
                .as("搜索按页面的默认值开着")
                .isTrue();
        assertThat(properties.getSetting().isEnable()).isFalse();
    }
}
