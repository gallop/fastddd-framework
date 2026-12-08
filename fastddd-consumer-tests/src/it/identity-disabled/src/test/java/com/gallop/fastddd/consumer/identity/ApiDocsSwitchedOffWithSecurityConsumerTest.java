package com.gallop.fastddd.consumer.identity;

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
 * 安全模块 + 接口文档全关：生产环境常见的做法，只写框架的两个开关
 * （{@code fastddd.web.openapi.enabled=false}、{@code fastddd.web.knife4j.enabled=false}）。
 *
 * <p>以前这两个开关只让框架自己的配置不注册，文档地址和 knife4j 页面照样能打开，而且在安全模块的默认白名单里，
 * 不需要 token 就能看到全部接口清单。现在白名单里的这些入口一律 404、响应体是空的；业务接口照常要 token。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = IdentityDisabledConsumerTest.App.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "fastddd.web.knife4j.enabled=false"})
@AutoConfigureMockMvc
class ApiDocsSwitchedOffWithSecurityConsumerTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs/swagger-config", "/doc.html",
            "/swagger-ui/index.html"})
    void closedEntryShouldBeNotFound(String entry) throws Exception {
        MvcResult result = mockMvc.perform(get(entry))
                .andExpect(status().isNotFound())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .as(entry + " 关掉后不返回任何内容").isEmpty();
    }

    @Test
    void businessEndpointShouldStillNeedAToken() throws Exception {
        mockMvc.perform(get("/api/probe/secured"))
                .andExpect(status().isUnauthorized());
    }
}
