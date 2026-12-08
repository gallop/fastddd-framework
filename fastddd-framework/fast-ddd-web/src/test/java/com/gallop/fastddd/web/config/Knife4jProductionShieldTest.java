package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 规则 1、规则 2：生产屏蔽只写框架的写法（{@code fastddd.web.knife4j.production=true}），没写增强开关。
 * 以前这项配置不起作用；现在增强自动打开，knife4j 的屏蔽对页面、swagger-ui 和接口文档生效，业务接口不受影响。
 * 用真实的端口请求：屏蔽是 knife4j 的过滤器做的。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "fastddd.web.knife4j.production=true")
class Knife4jProductionShieldTest {

    /** knife4j 的 {@code JakartaProductionSecurityFilter} 写死的一句提示。 */
    private static final String SHIELD = "You do not have permission to access this page";

    private static final List<String> DOCUMENT_ENTRIES = List.of(
            "/v3/api-docs", "/v3/api-docs/default", "/v3/api-docs.yaml/default", "/v3/api-docs/swagger-config");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }

    @Test
    void theShieldShouldSwitchTheEnhancementOnByItself() {
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(environment.getProperty("knife4j.production")).isEqualTo("true");
        assertThat(properties.isProduction()).isTrue();
    }

    @Test
    void theKnife4jPageShouldBeShielded() {
        ResponseEntity<String> page = get("/doc.html");

        assertThat(page.getStatusCode().value()).isEqualTo(200);
        assertThat(page.getBody()).isEqualTo(SHIELD);
    }

    @Test
    void everyDocumentsEntryShouldBeShielded() {
        for (String entry : DOCUMENT_ENTRIES) {
            ResponseEntity<String> response = get(entry);

            assertThat(response.getStatusCode().value()).as(entry).isEqualTo(200);
            assertThat(response.getBody()).as(entry + " 不再返回文档内容").isEqualTo(SHIELD);
        }
    }

    @Test
    void swaggerUiShouldBeShielded() {
        ResponseEntity<String> page = get("/swagger-ui/index.html");

        assertThat(page.getBody()).isEqualTo(SHIELD);
    }

    @Test
    void theBusinessEndpointsShouldNotBeAffected() {
        ResponseEntity<String> response = get("/test/success");

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotEqualTo(SHIELD);
    }
}
