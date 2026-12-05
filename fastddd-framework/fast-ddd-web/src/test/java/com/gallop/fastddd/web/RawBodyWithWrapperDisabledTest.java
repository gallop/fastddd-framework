package com.gallop.fastddd.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 响应包装关闭时，{@code byte[]} 返回值应原样输出。
 *
 * <p>测试上下文显式关闭响应包装（{@code fastddd.web.response-wrapper.enabled=false}），
 * 与 {@link RawBodyWithWrapperEnabledTest} 成对：两种开关下结论一致。
 *
 * <p>回归背景（issue #9）：框架的 Jackson 转换器排在 {@code ByteArrayHttpMessageConverter}
 * 前面，{@code byte[]} 被序列化成 base64 字符串，springdoc 的 {@code /v3/api-docs} 因此不可读。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.response-wrapper.enabled=false")
@AutoConfigureMockMvc
class RawBodyWithWrapperDisabledTest {

    private static final String WRAPPED_OBJECT_ENDPOINT = "/test/wrapper/object";
    private static final String BYTES_ENDPOINT = "/test/wrapper/bytes";
    private static final String BYTES_ECHO_ENDPOINT = "/test/wrapper/bytes/echo";
    private static final byte[] RAW_JSON = "{\"raw\":true}".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void wrapperShouldBeDisabledInThisContext() throws Exception {
        // 自检：确认本类真的运行在「响应包装关闭」的上下文里，否则下面的断言证明不了关闭态的行为
        JsonNode result = objectMapper.readTree(mockMvc.perform(get(WRAPPED_OBJECT_ENDPOINT))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        assertThat(result.has("code")).as("包装关闭时普通对象端点不应带信封字段").isFalse();
        assertThat(result.at("/name").asText("")).isEqualTo("自动包装测试");
    }

    @Test
    void byteArrayEndpointShouldReturnRawJson() throws Exception {
        MvcResult result = mockMvc.perform(get(BYTES_ENDPOINT))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray())
                .as("byte[] 应原样输出，不能变成 base64 字符串")
                .isEqualTo(RAW_JSON);
        assertThat(isApplicationJson(result.getResponse().getContentType()))
                .as("byte[] 端点声明的 produces 要原样保留，实际是 %s", result.getResponse().getContentType())
                .isTrue();
    }

    private static boolean isApplicationJson(String contentType) {
        return contentType != null && MediaType.parseMediaType(contentType).isCompatibleWith(MediaType.APPLICATION_JSON);
    }

    @Test
    void byteArrayRequestBodyShouldBeReadAsRawBytes() throws Exception {
        // 转换器列表读写共用：byte[] 的转换器排到最前后，@RequestBody byte[] 也由它读取
        byte[] body = mockMvc.perform(post(BYTES_ECHO_ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(RAW_JSON))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(body).as("@RequestBody byte[] 应拿到原始请求体").isEqualTo(RAW_JSON);
    }

    @Test
    void openApiDocumentShouldBeRawJson() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode document = objectMapper.readTree(body);

        assertThat(document.isObject())
                .as("/v3/api-docs 应返回文档本身，而不是 base64 字符串")
                .isTrue();
        assertThat(document.at("/paths/~1test~1wrapper~1bytes").isMissingNode())
                .as("文档应包含 byte[] 端点")
                .isFalse();
    }
}
