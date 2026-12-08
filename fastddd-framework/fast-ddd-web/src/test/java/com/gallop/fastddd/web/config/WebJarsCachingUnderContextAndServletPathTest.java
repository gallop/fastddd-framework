package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 应用配了 context path（{@code /app}）和 servlet path（{@code /api}）：框架注册的映射前面也带上这两段。页面里写的
 * 脚本地址是相对页面的，浏览器要的是 {@code /app/api/webjars/js/…}。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.servlet.context-path=/app",
        "spring.mvc.servlet.path=/api"})
class WebJarsCachingUnderContextAndServletPathTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + "/app/api" + path, String.class);
    }

    @Test
    void thePageAndItsStaticFilesShouldBeCachedTheSameWay() {
        ResponseEntity<String> page = get("/doc.html");
        assertThat(page.getStatusCode().value()).isEqualTo(200);
        assertThat(page.getHeaders().getCacheControl()).isEqualTo("no-cache");

        for (String script : Knife4jPageFiles.scriptsOf(page.getBody())) {
            ResponseEntity<String> response = get(script);

            assertThat(response.getStatusCode().value()).as(script).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(script).isEqualTo("max-age=604800, public");
        }
    }

    @Test
    void otherFilesUnderWebJarsShouldBeServedWithoutACachingTime() {
        ResponseEntity<String> helper = get("/webjars/oauth/oauth2.html");

        assertThat(helper.getStatusCode().value()).isEqualTo(200);
        assertThat(helper.getHeaders().getCacheControl()).isNull();
    }
}
