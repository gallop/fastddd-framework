package com.gallop.fastddd.consumer.webrespwrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归（issue #9）：springdoc 自己的端点不在响应包装范围内，否则 knife4j 读不到文档。
 *
 * <p>场景配置开了响应包装，同时关了接口文档。接口文档关掉后它的地址是 404，所以这里用测试属性把接口文档
 * 打开，在「响应包装开着、接口文档开着」的组合下验证。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = WebRespWrapApp.class, properties = "fastddd.web.openapi.enabled=true")
@AutoConfigureMockMvc
class OpenApiDocumentNotWrappedConsumerTest {

    @Autowired
    private MockMvc mockMvc;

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
