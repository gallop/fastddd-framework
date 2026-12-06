package com.gallop.fastddd.consumer.webrespoff;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归：类路径上没有 Spring Security 时，knife4j 文档页和每个分组的接口文档都要能打开。
 *
 * <p>场景本身的配置为了缩小启动面关闭了 OpenAPI；这里用属性把框架的 OpenAPI 与 knife4j 打开，
 * 还原「只引入 fast-ddd-starter、不开安全模块、想看接口文档」的常见组合。
 * 全局异常处理器曾直接引用 Spring Security 的类，springdoc 生成文档时解析不到，
 * {@code /v3/api-docs} 和所有 {@code /v3/api-docs/{group}} 都返回 500。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = WebRespOffApp.class, properties = {
        "fastddd.web.openapi.enabled=true",
        "fastddd.web.knife4j.enabled=true"})
@AutoConfigureMockMvc
class OpenApiWithoutSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    /** 冒烟检查：doc.html 是 knife4j UI 包里自带的静态资源，不经过接口文档接口。 */
    @Test
    void docPageShouldBeServed() throws Exception {
        mockMvc.perform(get("/doc.html"))
                .andExpect(status().isOk());
    }

    @Test
    void ungroupedDocumentShouldBeReturned() throws Exception {
        assertOpenApiDocument("/v3/api-docs");
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "fastddd-framework", "business-api"})
    void groupedDocumentShouldBeReturned(String group) throws Exception {
        // knife4j 页面实际请求的就是带分组名的地址
        assertOpenApiDocument("/v3/api-docs/" + group);
    }

    /**
     * 回归（issue #9 + 没有安全模块时文档接口 500）：springdoc 的 {@code /v3/api-docs} 返回 {@code byte[]}，
     * 本场景没有引入 Spring Security，接口文档也必须能正常打开，且是文档本身而不是 base64 字符串。
     *
     * <p>场景配置里 {@code fastddd.web.openapi.enabled=false} 现在会真的关掉接口文档（地址返回 404，
     * 见 {@link ApiDocsSwitchedOffConsumerTest}），所以这项和本类其余测试一样，在打开接口文档的上下文里验证。
     */
    @Test
    void shouldReturnOpenApiDocumentAsJson() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode document = new ObjectMapper().readTree(body);
        assertThat(document.isObject())
                .as("/v3/api-docs 应返回文档本身，而不是 base64 字符串").isTrue();
        assertThat(document.has("paths")).isTrue();
    }

    private void assertOpenApiDocument(String path) throws Exception {
        String body = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode document = new ObjectMapper().readTree(body);
        assertThat(document.isObject())
                .as(path + " 应返回 OpenAPI 文档对象").isTrue();
        assertThat(document.at("/openapi").asText(""))
                .as(path + " 应带 openapi 版本字段").startsWith("3.");
    }
}
