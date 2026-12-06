package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 框架自己的 knife4j 配置关掉、只由 knife4j starter 的自动配置注册 {@code Knife4jOpenApiCustomizer} 时，
 * 文档同样要能打开：替换不能依赖 bean 是从哪里注册进来的。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.knife4j.enabled=false",
        "knife4j.enable=true",
        "knife4j.setting.footer-custom-content=registered-by-starter"})
@AutoConfigureMockMvc
class Knife4jEnhancementRegisteredByStarterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void documentShouldBeServedWithTheEnhancementSettings() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs");

        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText())
                .isEqualTo("registered-by-starter");
    }

    @Test
    void theCustomizerOfTheStarterShouldBeReplaced() {
        assertThat(applicationContext.getBeansOfType(GlobalOpenApiCustomizer.class).values())
                .extracting(Object::getClass)
                .doesNotContain(Knife4jOpenApiCustomizer.class);
    }
}
