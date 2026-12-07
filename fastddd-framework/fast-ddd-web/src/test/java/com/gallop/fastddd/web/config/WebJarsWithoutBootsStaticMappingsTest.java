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
 * 应用关掉了 Spring Boot 的静态资源映射（{@code spring.web.resources.add-mappings=false}）。这时 {@code /webjars/} 下
 * 只有框架注册的映射在提供，所以除了 knife4j 页面自己的四个目录，还要有一个照旧接住其余地址的 {@code /webjars/**}
 * （1.1.3 起就有）：少了它，knife4j 调试页签用的 OAuth2 授权页（{@code webjars/oauth/oauth2.html}）和应用用到的别的
 * webjar 都取不到，变成 500。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.web.resources.add-mappings=false")
class WebJarsWithoutBootsStaticMappingsTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }

    @Test
    void thePageAndItsStaticFilesShouldStillBeServed() {
        ResponseEntity<String> page = get("/doc.html");
        assertThat(page.getStatusCode().value()).isEqualTo(200);
        assertThat(page.getHeaders().getCacheControl()).isEqualTo("no-cache");

        ResponseEntity<String> script = get(Knife4jPageFiles.firstScriptOf(page.getBody()));
        assertThat(script.getStatusCode().value()).isEqualTo(200);
        assertThat(script.getHeaders().getCacheControl()).isEqualTo("max-age=604800, public");
    }

    @Test
    void otherFilesUnderWebJarsShouldStillBeServedWithoutACachingTime() {
        for (String file : new String[] {"/webjars/oauth/oauth2.html", "/webjars/oauth/axios.min.js",
                "/webjars/other-webjar/1.0/unhashed.css"}) {
            ResponseEntity<String> response = get(file);

            assertThat(response.getStatusCode().value()).as(file).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(file).isNull();
        }
    }
}
