package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 1、规则 2、规则 3：Basic 认证和账号只写框架的写法（{@code fastddd.web.knife4j.basic.*}），没写增强开关。
 * 以前这些配置不起作用；现在没带账号的请求是 401，带上账号正常，业务接口不受影响。
 * 用真实的端口请求：认证是 knife4j 的过滤器做的。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "fastddd.web.knife4j.basic.enable=true",
                "fastddd.web.knife4j.basic.username=doc-user",
                "fastddd.web.knife4j.basic.password=doc-password"})
class Knife4jBasicAuthTest {

    private static final String USERNAME = "doc-user";

    private static final String PASSWORD = "doc-password";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    private ResponseEntity<String> get(String path, TestRestTemplate template) {
        return template.getForEntity("http://localhost:" + port + path, String.class);
    }

    @Test
    void theBasicAuthShouldSwitchTheEnhancementOnAndReachKnife4j() {
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(environment.getProperty("knife4j.basic.enable")).isEqualTo("true");
        assertThat(properties.getBasic().isEnable()).isTrue();
    }

    @Test
    void theKnife4jPageShouldNeedTheCredentials() {
        ResponseEntity<String> anonymous = get("/doc.html", restTemplate);

        assertThat(anonymous.getStatusCode().value()).isEqualTo(401);
        assertThat(anonymous.getHeaders().getFirst("WWW-Authenticate")).startsWith("Basic");

        ResponseEntity<String> authenticated = get("/doc.html", restTemplate.withBasicAuth(USERNAME, PASSWORD));
        assertThat(authenticated.getStatusCode().value()).isEqualTo(200);
        assertThat(authenticated.getBody()).containsIgnoringCase("knife4j");
    }

    @Test
    void theDocumentsShouldNeedTheCredentials() {
        assertThat(get("/v3/api-docs/default", restTemplate).getStatusCode().value()).isEqualTo(401);

        ResponseEntity<String> authenticated = get("/v3/api-docs/default",
                restTemplate.withBasicAuth(USERNAME, PASSWORD));
        assertThat(authenticated.getStatusCode().value()).isEqualTo(200);
        assertThat(authenticated.getBody()).contains("\"paths\"");
    }

    @Test
    void wrongCredentialsShouldBeRefused() {
        assertThat(get("/doc.html", restTemplate.withBasicAuth(USERNAME, "not-the-password"))
                .getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void theBusinessEndpointsShouldNotNeedTheCredentials() {
        assertThat(get("/test/success", restTemplate).getStatusCode().value()).isEqualTo(200);
    }
}
