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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：用原生写法关闭文档（{@code springdoc.api-docs.enabled=false}）得到同样的结果——以前这些地址是
 * 500，knife4j 页面留着一个空页面。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "springdoc.api-docs.enabled=false")
@AutoConfigureMockMvc
class ApiDocsSwitchedOffNativelyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @Test
    void everyDocumentsEntryShouldBeGone() throws Exception {
        assertClosed(mockMvc, DOCUMENT_ENTRIES);
        assertClosed(mockMvc, SWAGGER_UI_ENTRIES);
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
        request(mockMvc, "/test/success").andExpect(status().isOk());
    }

    @Test
    void theFrameworkSideShouldFollowTheNativeSwitch() {
        assertThat(environment.getProperty("fastddd.web.openapi.enabled")).isEqualTo("false");
        assertThat(applicationContext.getBeansOfType(GroupedOpenApi.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(OpenAPI.class)).isEmpty();
    }
}
