package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.SWAGGER_UI_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：swagger-ui 和 knife4j 页面都关着、接口文档开着。文档照常，swagger-ui 的入口和页面、knife4j 页面
 * 都是 404。
 *
 * <p>{@code /v3/api-docs/swagger-config} 这时不归这里管：接口文档开着，springdoc 的控制器先接走它（当成不存在的
 * 分组），和改动前一样。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "springdoc.swagger-ui.enabled=false",
        "fastddd.web.knife4j.enabled=false"})
@AutoConfigureMockMvc
class SwaggerUiAndKnife4jPageSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theDocumentsShouldStay() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs/default").has("paths")).isTrue();
        mockMvc.perform(get("/v3/api-docs.yaml/default")).andExpect(status().isOk());
    }

    @Test
    void swaggerUiShouldBeGone() throws Exception {
        assertClosed(mockMvc, SWAGGER_UI_ENTRIES);
    }

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }
}
