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
}
