package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：应用配了 context path（{@code /app}）和 servlet path（{@code /api}）。关掉的入口是相对 servlet 的地址，
 * 整体前面带上这两段：{@code /app/api/doc.html} 是 404，业务接口照常。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "server.servlet.context-path=/app",
        "spring.mvc.servlet.path=/api"})
@AutoConfigureMockMvc
class ApiDocsSwitchedOffUnderContextAndServletPathTest {

    private static final String[] CLOSED_ENTRIES = {
            "/doc.html", "/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs.yaml",
            "/v3/api-docs/swagger-config", "/swagger-ui.html", "/swagger-ui/index.html"};

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theClosedEntriesShouldBeGoneUnderBothPaths() throws Exception {
        for (String entry : CLOSED_ENTRIES) {
            MvcResult result = mockMvc.perform(get("/app/api" + entry).contextPath("/app").servletPath("/api"))
                    .andReturn();
            assertThat(result.getResponse().getStatus()).as("GET /app/api" + entry).isEqualTo(404);
            assertThat(result.getResponse().getContentAsString()).as("GET /app/api" + entry + " 的响应体").isEmpty();
        }
    }

    @Test
    void theApplicationShouldKeepWorking() throws Exception {
        mockMvc.perform(get("/app/api/test/success").contextPath("/app").servletPath("/api"))
                .andExpect(status().isOk());
    }
}
