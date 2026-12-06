package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.DOCUMENT_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.SWAGGER_UI_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 4：接口文档关着时 swagger-ui 一起关，哪怕显式写了 {@code springdoc.swagger-ui.enabled=true}。
 *
 * <p>springdoc 注册 swagger-ui 要有接口文档的配置类，文档关着时它注册不了，写 true 也开不了。以前这些地址没有人接，
 * 落到静态资源映射上被兜成 500。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "springdoc.swagger-ui.enabled=true"})
@AutoConfigureMockMvc
class ApiDocsSwitchedOffWithSwaggerUiOnTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void theSwaggerUiShouldBeGone() throws Exception {
        assertClosed(mockMvc, SWAGGER_UI_ENTRIES);
    }

    @Test
    void theDocumentsAndTheKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, DOCUMENT_ENTRIES);
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }

    @Test
    void theNativeSwitchShouldBeOffInSpiteOfWhatTheUserWrote() {
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
    }
}
