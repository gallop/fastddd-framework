package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import com.github.xiaoymin.knife4j.spring.extension.Knife4jOpenApiCustomizer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 应用自己声明 {@code Knife4jOpenApiCustomizer} Bean 时的情况。
 *
 * <p>这里没有开 {@code knife4j.enable}：knife4j 的自动配置不生效，上下文里没有 knife4j 的属性 Bean，
 * 应用是用自己 new 出来的配置对象构造这个 Bean 的。替换后的对象必须沿用这份配置。
 * 应用自己写的子类不动。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class,
        UserKnife4jCustomizers.WithOwnProperties.class,
        UserKnife4jCustomizers.Subclass.class})
@AutoConfigureMockMvc
class Knife4jUserDefinedCustomizerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void documentShouldBeServedWithTheSettingsOfTheApplication() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs");

        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText())
                .as("替换后的对象要沿用应用自己 new 出来的那份 knife4j 配置")
                .isEqualTo("user-defined");
    }

    @Test
    void theBeanOfTheExactKnife4jClassShouldBeReplaced() {
        assertThat(applicationContext.getBean("userKnife4jOpenApiCustomizer").getClass())
                .isNotEqualTo(Knife4jOpenApiCustomizer.class);
    }

    @Test
    void aSubclassWrittenByTheApplicationShouldBeLeftAlone() {
        assertThat(applicationContext.getBean("userSubclassCustomizer").getClass())
                .isEqualTo(UserKnife4jCustomizers.UserSubclassCustomizer.class);
    }

    @Test
    void theSubclassOfTheApplicationShouldStillDoItsOwnWork() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs").at("/x-user-subclass").asBoolean()).isTrue();
    }
}
