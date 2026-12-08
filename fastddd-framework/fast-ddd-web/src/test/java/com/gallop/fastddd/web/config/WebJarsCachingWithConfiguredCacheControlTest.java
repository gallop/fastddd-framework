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
 * 配置了 {@code spring.web.resources.cache.cachecontrol}：knife4j 页面自己的静态文件跟着它走，和 Spring Boot 自己注册的
 * 静态资源映射一致（框架的 7 天只在没有配置时才用，不让使用者的配置在这里失效）。{@code /webjars/} 下别的文件还是不带
 * 缓存时间：它们由框架注册的 {@code /webjars/**} 映射提供（1.1.3 起就是这样，Spring Boot 自己的那个 webjars 映射被它
 * 盖住了），这个映射不读 Spring Boot 的缓存配置，和以前一样。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.web.resources.cache.cachecontrol.max-age=1h")
class WebJarsCachingWithConfiguredCacheControlTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }

    @Test
    void theConfiguredCachingTimeShouldWinOverTheFrameworksDefault() {
        ResponseEntity<String> script = get(Knife4jPageFiles.firstScriptOf(get("/doc.html").getBody()));

        assertThat(script.getStatusCode().value()).isEqualTo(200);
        assertThat(script.getHeaders().getCacheControl()).isEqualTo("max-age=3600");
    }

    @Test
    void otherFilesUnderWebJarsShouldGetNoCachingTime() {
        for (String file : new String[] {"/webjars/oauth/oauth2.html", "/webjars/other-webjar/1.0/unhashed.css"}) {
            ResponseEntity<String> response = get(file);

            assertThat(response.getStatusCode().value()).as(file).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(file + " 的缓存时间").isNull();
        }
    }
}
