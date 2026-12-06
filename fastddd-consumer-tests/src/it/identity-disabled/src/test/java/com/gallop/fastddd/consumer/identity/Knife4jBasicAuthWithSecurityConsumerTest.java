package com.gallop.fastddd.consumer.identity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全模块 + knife4j：Basic 认证和账号只写框架的写法（{@code fastddd.web.knife4j.basic.*}）。
 *
 * <p>以前这样写不起作用：账号没有传给 knife4j，文档和页面不需要密码就能打开。现在没有账号的请求是 401，
 * 带上账号正常。文档地址在安全模块的默认白名单里，请求先过安全模块、再由 knife4j 的过滤器要账号；
 * 这组账号只对文档有效，拿它访问业务接口仍然是 401。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = IdentityDisabledConsumerTest.App.class, properties = {
        "fastddd.web.knife4j.basic.enable=true",
        "fastddd.web.knife4j.basic.username=doc-user",
        "fastddd.web.knife4j.basic.password=doc-password"})
@AutoConfigureMockMvc
class Knife4jBasicAuthWithSecurityConsumerTest {

    private static final String USERNAME = "doc-user";

    private static final String PASSWORD = "doc-password";

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/doc.html", "/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs/swagger-config"})
    void documentsEntryShouldNeedTheCredentials(String entry) throws Exception {
        var anonymous = mockMvc.perform(get(entry))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse();
        assertThat(anonymous.getHeader("WWW-Authenticate")).as(entry + " 提示需要 Basic 认证").startsWith("Basic");

        mockMvc.perform(get(entry).header("Authorization", basic(USERNAME, PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void wrongCredentialsShouldBeRefused() throws Exception {
        mockMvc.perform(get("/doc.html").header("Authorization", basic(USERNAME, "not-the-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theCredentialsShouldNotOpenBusinessEndpoints() throws Exception {
        mockMvc.perform(get("/api/probe/secured").header("Authorization", basic(USERNAME, PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    private static String basic(String username, String password) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }
}
