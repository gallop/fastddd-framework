package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 1、规则 2：增强显式关着（只写了框架的写法 {@code fastddd.web.knife4j.enhance=false}）。文档里没有
 * {@code x-setting}，knife4j 页面和文档本身照常；框架的 {@link Knife4jProperties} 报告的也是「没开」。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.knife4j.enhance=false")
@AutoConfigureMockMvc
class Knife4jEnhancementSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void theEnhancementShouldBeOff() {
        assertThat(environment.getProperty("knife4j.enable")).isNotEqualTo("true");
        assertThat(properties.isEnhance()).isFalse();
    }

    @Test
    void theDocumentsShouldCarryNoEnhancementSettings() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs").at("/x-openapi").isMissingNode()).isTrue();
    }

    @Test
    void theKnife4jPageShouldStayAvailable() throws Exception {
        request(mockMvc, "/doc.html").andExpect(status().isOk());
    }
}
