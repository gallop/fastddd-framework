package com.gallop.fastddd.consumer.identity;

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
 * 安全模块 + knife4j：生产屏蔽只写框架的写法（{@code fastddd.web.knife4j.production=true}）。
 *
 * <p>以前这样写不起作用：框架的开关没有传给 knife4j，文档和页面照常对所有人可见。现在屏蔽生效，
 * knife4j 页面和接口文档不再返回内容；屏蔽不涉及业务接口，业务接口照常由安全模块保护。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = IdentityDisabledConsumerTest.App.class,
        properties = "fastddd.web.knife4j.production=true")
@AutoConfigureMockMvc
class Knife4jProductionShieldWithSecurityConsumerTest {

    /** knife4j 的生产屏蔽写死的一句提示。 */
    private static final String SHIELD = "You do not have permission to access this page";

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/doc.html", "/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs/swagger-config",
            "/swagger-ui/index.html"})
    void documentsEntryShouldBeShielded(String entry) throws Exception {
        String body = mockMvc.perform(get(entry))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).as(entry + " 不再返回文档内容").isEqualTo(SHIELD);
    }

    @Test
    void businessEndpointShouldStillNeedAToken() throws Exception {
        mockMvc.perform(get("/api/probe/secured"))
                .andExpect(status().isUnauthorized());
    }
}
