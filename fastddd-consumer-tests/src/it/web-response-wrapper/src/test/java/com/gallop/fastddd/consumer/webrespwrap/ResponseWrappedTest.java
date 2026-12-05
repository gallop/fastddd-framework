package com.gallop.fastddd.consumer.webrespwrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * WEB-002 验收第 1 条（场景②）：opt-in 后响应 = ApiResponse 信封。
 *
 * <p>断言：code=200、data.id 为字符串（Long→String）、data.time 为框架格式 "yyyy-MM-dd HH:mm:ss"、
 * data.name 原样。证明 opt-in 后行为与既有 JSON 契约的改写是「显式同意」的。
 *
 * @author gallop
 * @since 2026-08-12
 */
@SpringBootTest(classes = WebRespWrapApp.class)
@AutoConfigureMockMvc
class ResponseWrappedTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnEnvelopeWithWrappedData() throws Exception {
        String body = mockMvc.perform(MockMvcRequestBuilders.get("/demo"))
                .andExpect(status().isOk())
                // 信封字段存在
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists())
                // data 体内为原始字段
                .andExpect(jsonPath("$.data.name").value("gallop"))
                // Long → 字符串
                .andExpect(jsonPath("$.data.id").value("9007199254740992"))
                // 框架日期格式
                .andExpect(jsonPath("$.data.time").value("2026-08-12 10:30:00"))
                .andReturn().getResponse().getContentAsString();

        // 明确锁定 Long 为字符串形态（带引号）
        org.assertj.core.api.Assertions.assertThat(body)
                .contains("\"id\":\"9007199254740992\"")
                .doesNotContain("\"id\":9007199254740992");
    }

    /**
     * 回归（issue #9）：{@code byte[]} 是原始响应体，响应包装开启时也要原样输出。
     * 包装后 {@code ByteArrayHttpMessageConverter} 写不了信封对象，接口会 500。
     */
    @Test
    void shouldReturnByteArrayBodyAsIs() throws Exception {
        byte[] body = mockMvc.perform(MockMvcRequestBuilders.get("/demo/bytes"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        org.assertj.core.api.Assertions.assertThat(body).isEqualTo(DemoController.RAW_JSON);
    }

    /**
     * 回归（issue #9）：springdoc 自己的端点不在响应包装范围内，否则 knife4j 读不到文档。
     *
     * <p>场景配置里的 {@code fastddd.web.openapi.enabled=false} 只关闭框架自己的 OpenAPI 配置，
     * springdoc 的 {@code /v3/api-docs} 端点仍然注册，所以这里可以直接请求它。
     */
    @Test
    void shouldReturnOpenApiDocumentAsIs() throws Exception {
        JsonNode document = new ObjectMapper().readTree(
                mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());

        org.assertj.core.api.Assertions.assertThat(document.isObject())
                .as("开启响应包装时 /v3/api-docs 仍应是文档本身，而不是信封或 base64 字符串").isTrue();
        org.assertj.core.api.Assertions.assertThat(document.has("paths"))
                .as("/v3/api-docs 应返回 OpenAPI 文档").isTrue();
        org.assertj.core.api.Assertions.assertThat(document.has("code")).isFalse();
    }

    /**
     * 回归（issue #9）：springdoc 的 swagger-config 返回 Map，不在响应包装范围内，否则 knife4j 读不到分组配置。
     */
    @Test
    void shouldReturnSwaggerConfigAsIs() throws Exception {
        JsonNode swaggerConfig = new ObjectMapper().readTree(
                mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs/swagger-config"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());

        org.assertj.core.api.Assertions.assertThat(swaggerConfig.at("/configUrl").asText(""))
                .as("开启响应包装时 swagger-config 的 configUrl 应在顶层，而不是包进 data")
                .isEqualTo("/v3/api-docs/swagger-config");
        org.assertj.core.api.Assertions.assertThat(swaggerConfig.has("code")).isFalse();
    }
}
