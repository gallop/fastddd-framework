package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.DOCUMENT_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;

/**
 * 应用改了静态资源目录（里面没有 {@code classpath:/META-INF/resources/}）：knife4j 页面由框架自己注册的资源映射
 * 提供，不在 Spring Boot 的默认静态资源目录里。文档关掉后它照样要关，所以判断 {@code /doc.html} 是不是 knife4j 的
 * 页面时，要把 knife4j 页面所在的 {@code META-INF/resources} 也算上。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "spring.web.resources.static-locations=classpath:/static/"})
@AutoConfigureMockMvc
class ApiDocsSwitchedOffWithCustomStaticLocationsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }

    @Test
    void theDocumentsShouldBeGone() throws Exception {
        assertClosed(mockMvc, DOCUMENT_ENTRIES);
    }
}
