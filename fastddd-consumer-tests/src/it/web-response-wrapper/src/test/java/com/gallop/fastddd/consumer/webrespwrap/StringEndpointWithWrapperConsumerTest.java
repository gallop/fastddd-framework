package com.gallop.fastddd.consumer.webrespwrap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 回归（issue #9）：响应包装开启时，返回 String 的接口被要求 {@code text/plain}，要返回原始字符串。
 *
 * <p>这时选中的是 StringHttpMessageConverter，它只能写字符串；把字符串换成信封对象会 ClassCastException，
 * 修复前接口是 500。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = WebRespWrapApp.class)
@AutoConfigureMockMvc
class StringEndpointWithWrapperConsumerTest {

    private static final String TEXT = "Hello ApiResponse Wrapper";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void stringEndpointShouldReturnRawTextWhenClientAsksForTextPlain() throws Exception {
        MvcResult result = mockMvc.perform(get("/demo/text").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .as("客户端要 text/plain 时返回原始字符串，不套信封")
                .isEqualTo(TEXT);
    }

    @Test
    void stringEndpointShouldStillBeWrappedWhenClientAcceptsJson() throws Exception {
        mockMvc.perform(get("/demo/text").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(TEXT));
    }
}
