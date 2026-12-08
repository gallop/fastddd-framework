package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 测试辅助：请求接口文档地址并解析成 JSON。
 *
 * @author gallop
 * @since 2026-12-06
 */
final class ApiDocuments {

    /** 默认地址下的接口文档入口（分组文档的 yaml 地址是 {@code /v3/api-docs.yaml/{分组}}）。 */
    static final String[] DOCUMENT_ENTRIES = {
            "/v3/api-docs", "/v3/api-docs/", "/v3/api-docs/default", "/v3/api-docs.yaml",
            "/v3/api-docs.yaml/", "/v3/api-docs.yaml/default", "/v3/api-docs/swagger-config"};

    /** 默认地址下 swagger-ui 的入口和页面。 */
    static final String[] SWAGGER_UI_ENTRIES = {
            "/swagger-ui.html", "/swagger-ui.html/", "/swagger-ui/", "/swagger-ui/index.html",
            "/swagger-ui/swagger-ui.css"};

    /** knife4j 页面。 */
    static final String[] KNIFE4J_PAGE_ENTRIES = {"/doc.html", "/doc.html/"};

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ApiDocuments() {
    }

    static JsonNode document(MockMvc mockMvc, String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode parsed = MAPPER.readTree(result.getResponse().getContentAsString());
        assertThat(parsed.has("paths"))
                .as(path + " 应直接返回 OpenAPI 文档，而不是信封")
                .isTrue();
        return parsed;
    }

    /**
     * 换一个主机名和端口去请求文档。springdoc 按请求自己的地址生成服务器地址，要验证它跟着请求走。
     */
    static JsonNode documentRequestedFrom(MockMvc mockMvc, String path, String host, int port) throws Exception {
        MvcResult result = mockMvc.perform(get(path).with(request -> {
            request.setServerName(host);
            request.setServerPort(port);
            return request;
        })).andExpect(status().isOk()).andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString());
    }

    /** 发 GET 请求，返回结果供调用方断言状态码和响应头。 */
    static ResultActions request(MockMvc mockMvc, String path) throws Exception {
        return mockMvc.perform(get(path));
    }

    /** 请求一个返回 200 的地址并解析成 JSON（不要求是 OpenAPI 文档）。 */
    static JsonNode json(MockMvc mockMvc, String path) throws Exception {
        return MAPPER.readTree(request(mockMvc, path).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    /** 取出文档根节点 {@code tags} 里指定名字的那个。 */
    static JsonNode tag(JsonNode tags, String name) {
        for (JsonNode tag : tags) {
            if (name.equals(tag.path("name").asText())) {
                return tag;
            }
        }
        throw new AssertionError("文档的 tags 里没有 " + name + "：" + tags);
    }

    /** 每个地址都是 404，响应体是空的（不是信封，也不是 500）。 */
    static void assertClosed(MockMvc mockMvc, String... paths) throws Exception {
        for (String path : paths) {
            MvcResult result = mockMvc.perform(get(path)).andReturn();
            assertThat(result.getResponse().getStatus()).as("GET " + path).isEqualTo(404);
            assertThat(result.getResponse().getContentAsString()).as("GET " + path + " 的响应体").isEmpty();
        }
    }
}
