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
 * 界面语言按 knife4j 文档里的写法（{@code en-US}）直接写在 knife4j 那边。knife4j 的语言枚举常量名是 {@code EN}，
 * Spring Boot 绑定枚举只认常量名，它自己绑不上这个写法，应用启动失败。框架替它折算成绑得上的写法。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = "knife4j.setting.language=en-US")
@AutoConfigureMockMvc
class Knife4jLanguageAsKnife4jDocumentsItTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void theLanguageShouldReachTheDocumentInKnife4jsOwnSpelling() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs").at("/x-openapi/x-setting");

        assertThat(settings.path("language").asText()).isEqualTo("en-US");
        assertThat(environment.getProperty("knife4j.setting.language")).isEqualTo("EN");
    }
}
