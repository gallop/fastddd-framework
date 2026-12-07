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
 * 配置了 {@code spring.web.resources.cache.period}：knife4j 页面自己的静态文件跟着它走，和 Spring Boot 自己注册的
 * 静态资源映射一致（框架的 7 天只在两项都没配置时才用，不让使用者的配置在这里失效）。页面本身每次都向服务器确认。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.web.resources.cache.period=30d")
class WebJarsCachingWithConfiguredCachePeriodTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }

    @Test
    void theConfiguredCachingPeriodShouldWinOverTheFrameworksDefault() {
        ResponseEntity<String> page = get("/doc.html");
        ResponseEntity<String> script = get(Knife4jPageFiles.firstScriptOf(page.getBody()));

        assertThat(script.getStatusCode().value()).isEqualTo(200);
        assertThat(script.getHeaders().getCacheControl()).isEqualTo("max-age=2592000");
    }

    @Test
    void thePageItselfShouldStillBeConfirmedWithTheServerEveryTime() {
        assertThat(get("/doc.html").getHeaders().getCacheControl()).isEqualTo("no-cache");
    }
}
