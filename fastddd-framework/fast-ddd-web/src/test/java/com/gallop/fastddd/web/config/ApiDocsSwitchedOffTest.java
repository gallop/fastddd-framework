package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.DOCUMENT_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.SWAGGER_UI_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：{@code fastddd.web.openapi.enabled=false} 时关就关干净——文档、swagger-ui、knife4j 页面的入口
 * 全部 404，框架自己的 OpenAPI 配置也不注册。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.openapi.enabled=false")
@AutoConfigureMockMvc
class ApiDocsSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @Test
    void theDocumentsShouldBeGone() throws Exception {
        assertClosed(mockMvc, DOCUMENT_ENTRIES);

        assertThat(mockMvc.perform(post("/v3/api-docs")).andReturn().getResponse().getStatus())
                .as("别的请求方法也是 404")
                .isEqualTo(404);
    }

    @Test
    void swaggerUiShouldBeGone() throws Exception {
        assertClosed(mockMvc, SWAGGER_UI_ENTRIES);
    }

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }

    @Test
    void theRestOfTheApplicationShouldKeepWorking() throws Exception {
        request(mockMvc, "/test/success").andExpect(status().isOk());
    }

    @Test
    void theFrameworkOpenApiBeansShouldNotBeRegistered() {
        assertThat(applicationContext.getBeansOfType(GroupedOpenApi.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(OpenAPI.class)).isEmpty();
    }

    @Test
    void theNativeSwitchesShouldFollowTheFrameworkOne() {
        assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
    }
}
