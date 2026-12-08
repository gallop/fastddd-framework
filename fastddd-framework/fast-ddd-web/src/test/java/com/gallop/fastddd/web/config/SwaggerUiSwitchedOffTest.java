package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.SWAGGER_UI_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：{@code springdoc.swagger-ui.enabled=false} 时 swagger-ui 的入口和页面是 404（以前是 500），
 * 文档和 knife4j 页面照常。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "springdoc.swagger-ui.enabled=false")
@AutoConfigureMockMvc
class SwaggerUiSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void swaggerUiShouldBeGone() throws Exception {
        assertClosed(mockMvc, SWAGGER_UI_ENTRIES);
    }

    @Test
    void theDocumentsAndTheKnife4jPageShouldStay() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs/business-api").has("paths")).isTrue();
        assertThat(ApiDocuments.json(mockMvc, "/v3/api-docs/swagger-config").path("configUrl").asText())
                .isEqualTo("/v3/api-docs/swagger-config");
        assertThat(ApiDocuments.request(mockMvc, "/doc.html").andReturn().getResponse().getStatus()).isEqualTo(200);
    }
}
