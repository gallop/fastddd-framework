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
 * 响应包装开启时，原始响应体和接口文档端点不能被包装。
 *
 * <p>测试上下文由 test {@code application.yml} 开启响应包装
 * （{@code fastddd.web.response-wrapper.enabled=true}）。包装关闭时见
 * {@link RawBodyWithWrapperDisabledTest}。
 *
 * <p>回归背景（issue #9）：{@code byte[]} 被 Jackson 转成 base64 字符串、springdoc 的
 * {@code /v3/api-docs/swagger-config} 被包成 {@code {code,message,data}}，knife4j 读不到文档，
 * 页面只剩空壳并提示「文档请求异常」。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = TestApplication.class)
@AutoConfigureMockMvc
class RawBodyWithWrapperEnabledTest {

    private static final String WRAPPED_OBJECT_ENDPOINT = "/test/wrapper/object";
    private static final String BYTES_ENDPOINT = "/test/wrapper/bytes";
    private static final String BYTES_ECHO_ENDPOINT = "/test/wrapper/bytes/echo";
    private static final byte[] RAW_JSON = "{\"raw\":true}".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void wrapperShouldBeEnabledInThisContext() throws Exception {
        // 自检：确认本类真的运行在「响应包装开启」的上下文里，否则下面的断言证明不了开启态的行为
        JsonNode envelope = objectMapper.readTree(mockMvc.perform(get(WRAPPED_OBJECT_ENDPOINT))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        assertThat(envelope.at("/code").asInt(Integer.MIN_VALUE))
                .as("普通对象端点应被包成信封").isEqualTo(200);
        assertThat(envelope.at("/data/name").asText("")).isEqualTo("自动包装测试");
    }

    @Test
    void byteArrayEndpointShouldReturnRawBody() throws Exception {
        MvcResult result = mockMvc.perform(get(BYTES_ENDPOINT))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray())
                .as("byte[] 应原样输出，既不是 base64 字符串，也不套信封")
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
    void openApiDocumentShouldBeReturnedAsIs() throws Exception {
        JsonNode document = openApiDocument();

        assertThat(document.isObject())
                .as("/v3/api-docs 应返回文档本身，而不是信封或 base64 字符串")
                .isTrue();
        assertThat(document.has("code")).as("文档顶层不应出现信封字段").isFalse();
        assertThat(document.at("/paths/~1test~1wrapper~1bytes").isMissingNode())
                .as("文档应包含 byte[] 端点")
                .isFalse();
    }

    @Test
    void groupedOpenApiDocumentShouldBeReturnedAsIs() throws Exception {
        // knife4j 实际请求的是带分组名的地址 /v3/api-docs/{group}，由 springdoc 的另一个控制器处理
        String body = mockMvc.perform(get("/v3/api-docs/default"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode document = objectMapper.readTree(body);

        assertThat(document.isObject())
                .as("/v3/api-docs/{group} 应返回文档本身，而不是信封或 base64 字符串")
                .isTrue();
        assertThat(document.has("code")).as("分组文档顶层不应出现信封字段").isFalse();
        assertThat(document.at("/paths/~1test~1wrapper~1bytes").isMissingNode())
                .as("default 分组的文档应包含 byte[] 端点")
                .isFalse();
    }

    @Test
    void swaggerConfigShouldBeReturnedAsIs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode config = objectMapper.readTree(body);

        assertThat(config.has("code")).as("swagger-config 顶层不应出现信封字段").isFalse();
        assertThat(config.at("/configUrl").asText("")).isEqualTo("/v3/api-docs/swagger-config");
        assertThat(config.at("/urls").isArray()).as("swagger-config 应带分组列表").isTrue();
    }

    @Test
    void openApiContractShouldDescribeByteArrayEndpointUnwrapped() throws Exception {
        JsonNode schema = openApiDocument()
                .at("/paths/~1test~1wrapper~1bytes/get/responses/200/content/application~1json/schema");

        assertThat(schema.isMissingNode()).as("byte[] 端点应出现在文档里").isFalse();
        assertThat(schema.at("/type").asText(""))
                .as("springdoc 对 byte[] 的原始描述是 string/byte")
                .isEqualTo("string");
        assertThat(schema.at("/format").asText("")).isEqualTo("byte");
        assertThat(schema.has("properties"))
                .as("byte[] 端点运行时不包装，文档契约也不能声明信封")
                .isFalse();
    }

    private JsonNode openApiDocument() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }
}
