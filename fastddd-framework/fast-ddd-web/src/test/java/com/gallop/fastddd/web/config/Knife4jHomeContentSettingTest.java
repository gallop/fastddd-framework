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
 * 界面设置 {@code home-custom-location}：首页的 markdown 内容直接写在配置里（框架写法），进入文档。
 * 只写 {@code home-custom-path} 时 knife4j 读那个文件、用文件内容覆盖这一项；这里不写它。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.knife4j.setting.enable-home-custom=true",
        "fastddd.web.knife4j.setting.home-custom-location=# My home content"})
@AutoConfigureMockMvc
class Knife4jHomeContentSettingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theHomeContentShouldReachTheDocument() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        assertThat(settings.path("enableHomeCustom").asBoolean()).isTrue();
        assertThat(settings.path("homeCustomLocation").asText()).isEqualTo("# My home content");
    }
}
