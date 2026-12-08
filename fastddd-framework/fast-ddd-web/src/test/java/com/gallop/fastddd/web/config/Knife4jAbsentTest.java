package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.Knife4jHiddenConfiguration;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 类路径上没有 knife4j 的类（项目把它的 starter 排除了）：应用照常启动，接口文档和 swagger-ui 照常，
 * 框架不因为找不到 knife4j 的类就去拦任何地址。
 *
 * <p>这个测试只藏了 knife4j 的类，放页面的那个 jar 还在。所以 {@code /doc.html} 仍由 Spring Boot 的默认
 * 静态资源映射提供，页面开关开着时框架不去动它。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, Knife4jHiddenConfiguration.class})
@AutoConfigureMockMvc
class Knife4jAbsentTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theAppShouldStartWithoutKnife4j() throws Exception {
        request(mockMvc, "/test/success").andExpect(status().isOk());
        assertThat(document(mockMvc, "/v3/api-docs").has("paths")).isTrue();
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void theKnife4jPageShouldBeLeftAloneWhileItsSwitchIsOn() throws Exception {
        assertThat(request(mockMvc, "/doc.html").andReturn().getResponse().getStatus()).isEqualTo(200);
    }
}
