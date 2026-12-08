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
 * knife4j 页面关着、生产屏蔽开着：{@code /doc.html} 先由 knife4j 的过滤器（Servlet 过滤器，排在 Spring MVC 前面）要账号密码，
 * 输对了才轮到框架把它变成 404。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "fastddd.web.knife4j.enabled=false",
                "fastddd.web.knife4j.basic.enable=true",
                "fastddd.web.knife4j.basic.username=doc-user",
                "fastddd.web.knife4j.basic.password=doc-password"})
class Knife4jPageSwitchedOffWithBasicAuthTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }


    @Test
    void thePageShouldAskForCredentialsFirst() {
        ResponseEntity<String> anonymous = get("/doc.html");

        assertThat(anonymous.getStatusCode().value()).isEqualTo(401);
        assertThat(anonymous.getHeaders().getFirst("WWW-Authenticate")).startsWith("Basic");
    }

    @Test
    void withCredentialsThePageShouldBeGone() {
        ResponseEntity<String> authenticated = restTemplate.withBasicAuth("doc-user", "doc-password")
                .getForEntity("http://localhost:" + port + "/doc.html", String.class);

        assertThat(authenticated.getStatusCode().value()).isEqualTo(404);
    }
}
