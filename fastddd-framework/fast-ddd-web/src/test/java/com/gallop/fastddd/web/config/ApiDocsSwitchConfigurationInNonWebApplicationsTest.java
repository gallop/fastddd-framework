package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.web.servlet.HandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 不是 Web 应用时（例如只跑消息监听、定时任务的应用引入了 {@code fast-ddd-web}），拦截文档地址的配置不注册，
 * 应用照常启动：它要用到的 {@code WebProperties} 只有 Web 应用才有。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ApiDocsSwitchConfigurationInNonWebApplicationsTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void nothingShouldBeRegisteredForInterceptingDocumentAddresses() {
        assertThat(context.getBeansOfType(ApiDocsSwitchConfiguration.class)).isEmpty();
        assertThat(context.getBeansOfType(HandlerMapping.class)).isEmpty();
    }
}
