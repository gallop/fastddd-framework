package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;

/**
 * 规则 4：关掉文档时，404 的是配置的那个地址，不是写死的默认地址。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "springdoc.api-docs.path=/openapi.json",
        "springdoc.swagger-ui.path=/docs/ui.html"})
@AutoConfigureMockMvc
class ApiDocsSwitchedOffWithCustomPathsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theConfiguredAddressesShouldBeGone() throws Exception {
        assertClosed(mockMvc,
                "/openapi.json", "/openapi.json/", "/openapi.json/default", "/openapi.json.yaml",
                "/openapi.json.yaml/", "/openapi.json.yaml/default", "/openapi.json/swagger-config",
                "/docs/ui.html", "/docs/ui.html/", "/docs/swagger-ui/", "/docs/swagger-ui/index.html",
                "/doc.html", "/doc.html/");
    }
}
