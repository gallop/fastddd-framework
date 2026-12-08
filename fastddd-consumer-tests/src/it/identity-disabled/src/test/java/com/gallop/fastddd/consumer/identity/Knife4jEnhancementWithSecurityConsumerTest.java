package com.gallop.fastddd.consumer.identity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全模块 + knife4j：增强开关只写框架的写法（{@code fastddd.web.knife4j.enhance=true}）。
 *
 * <p>以前这样写不起作用：框架的开关没有传给 knife4j，只认 knife4j 自己的 {@code knife4j.enable}。
 * 现在增强在带安全模块的应用里生效。文档地址和 knife4j 页面在安全模块的默认白名单里，不需要 token；
 * 业务接口照常要 token。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = IdentityDisabledConsumerTest.App.class,
        properties = "fastddd.web.knife4j.enhance=true")
@AutoConfigureMockMvc
class Knife4jEnhancementWithSecurityConsumerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theEnhancementShouldReachTheDocument() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs/default"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode document = new ObjectMapper().readTree(body);
        assertThat(document.path("x-openapi").isObject())
                .as("增强打开后，文档里带有 knife4j 的扩展内容（x-openapi）").isTrue();
    }

    @Test
    void theKnife4jPageShouldOpenWithoutAToken() throws Exception {
        String page = mockMvc.perform(get("/doc.html"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(page).containsIgnoringCase("knife4j");
    }

    @Test
    void businessEndpointShouldStillNeedAToken() throws Exception {
        mockMvc.perform(get("/api/probe/secured"))
                .andExpect(status().isUnauthorized());
    }
}
