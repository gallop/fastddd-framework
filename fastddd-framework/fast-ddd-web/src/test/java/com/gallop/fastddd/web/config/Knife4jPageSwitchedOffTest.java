package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：{@code fastddd.web.knife4j.enabled=false} 时只有 knife4j 页面（{@code /doc.html}）是 404，
 * 文档和 swagger-ui 照常。以前页面照样能打开（Spring Boot 的默认静态资源映射从 knife4j 的 jar 里读出来）。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.knife4j.enabled=false")
@AutoConfigureMockMvc
class Knife4jPageSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }

    @Test
    void theDocumentsAndSwaggerUiShouldStay() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs/default").has("paths")).isTrue();
        mockMvc.perform(get("/v3/api-docs.yaml/default"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("openapi:")));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
