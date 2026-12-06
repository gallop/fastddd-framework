package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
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
 * 增强模式开着，应用又自己声明了一个 {@code Knife4jOpenApiCustomizer} Bean：两个都要被替换。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, UserKnife4jCustomizers.WithContextProperties.class},
        properties = {
                "knife4j.enable=true",
                "knife4j.setting.footer-custom-content=enhancement-and-user-bean"})
@AutoConfigureMockMvc
class Knife4jEnhancementWithUserDefinedCustomizerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void documentShouldBeServed() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs");

        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText())
                .isEqualTo("enhancement-and-user-bean");
    }

    @Test
    void bothTheBeanOfKnife4jAndTheOneOfTheApplicationShouldBeReplaced() {
        assertThat(applicationContext.getBeansOfType(GlobalOpenApiCustomizer.class).values())
                .extracting(Object::getClass)
                .doesNotContain(Knife4jOpenApiCustomizer.class);
        assertThat(applicationContext.containsBean("knife4jOpenApiCustomizer")).isTrue();
        assertThat(applicationContext.containsBean("userKnife4jOpenApiCustomizer")).isTrue();
    }
}
