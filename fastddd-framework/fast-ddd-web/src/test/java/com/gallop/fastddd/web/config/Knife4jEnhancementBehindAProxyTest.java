package com.gallop.fastddd.web.config;

import com.example.project.web.knife4j.UserKnife4jCustomizers;
import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 有别的后处理器给 customizer 套代理时（例如应用开了 AOP），替换仍然要先完成：
 * 替换排在最前面，拿到的是原始对象；套代理的后处理器排在后面，套在替换后的对象上。
 *
 * <p>顺序反过来会怎样：套代理的先执行，替换看到的运行时类型成了代理类，不是 knife4j 那个类，
 * 于是不替换，文档照样 500。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, UserKnife4jCustomizers.Wrapping.class}, properties = {
        "knife4j.enable=true",
        "knife4j.setting.footer-custom-content=behind-a-proxy"})
@AutoConfigureMockMvc
class Knife4jEnhancementBehindAProxyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void documentShouldBeServedWhenCustomizersAreProxiedAfterTheReplacement() throws Exception {
        JsonNode document = document(mockMvc, "/v3/api-docs");

        assertThat(document.at("/x-openapi/x-setting/footerCustomContent").asText()).isEqualTo("behind-a-proxy");
    }

    @Test
    void theProxyShouldWrapTheReplacementAndNotTheKnife4jClass() {
        Object customizer = applicationContext.getBean("knife4jOpenApiCustomizer");

        assertThat(AopUtils.isCglibProxy(customizer)).isTrue();
        assertThat(customizer).isInstanceOf(Knife4jOpenApiCustomizerCompat.class);
    }
}
