package com.gallop.fastddd.consumer.webrespoff;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口文档关掉以后要真的打不开。
 *
 * <p>场景配置只写了框架的两个开关：{@code fastddd.web.openapi.enabled=false}、{@code fastddd.web.knife4j.enabled=false}。
 * 以前这两个开关只让框架自己的 OpenAPI 配置和 knife4j 配置不注册，springdoc 的文档地址、knife4j 页面、
 * swagger-ui 照样能打开，接口清单对所有人可见。现在这些入口一律 404，响应体是空的；业务接口不受影响。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = WebRespOffApp.class)
@AutoConfigureMockMvc
class ApiDocsSwitchedOffConsumerTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * 关掉接口文档后打不开的入口：文档本身和它下面的各个分组、yaml、swagger-config，knife4j 页面，swagger-ui。
     */
    @ParameterizedTest
    @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs.yaml", "/v3/api-docs.yaml/default",
            "/v3/api-docs/swagger-config", "/doc.html", "/swagger-ui.html", "/swagger-ui/index.html"})
    void closedEntryShouldBeNotFound(String entry) throws Exception {
        MvcResult result = mockMvc.perform(get(entry))
                .andExpect(status().isNotFound())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .as(entry + " 关掉后不返回任何内容").isEmpty();
    }

    @Test
    void businessEndpointShouldNotBeAffected() throws Exception {
        mockMvc.perform(get("/demo"))
                .andExpect(status().isOk());
    }
}
