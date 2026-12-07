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
 * 框架只给 knife4j 页面自己的静态文件加缓存时间，它们的文件名带内容哈希。{@code /webjars/**} 下别的文件不一定带：
 * 升级后地址不变、内容会变，加了缓存时间浏览器会拿着旧文件。它们照旧由框架注册的 {@code /webjars/**} 映射提供，
 * 不带缓存时间。其中有 knife4j 自己的 OAuth2 授权页（{@code webjars/oauth/}，调试页签 OAuth2 授权时用）。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OtherWebJarsCachingTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void otherFilesUnderWebJarsShouldGetNoCachingTime() {
        for (String file : new String[] {"/webjars/other-webjar/1.0/unhashed.css", "/webjars/oauth/oauth2.html",
                "/webjars/oauth/axios.min.js"}) {
            ResponseEntity<String> response = restTemplate.getForEntity("http://localhost:" + port + file, String.class);

            assertThat(response.getStatusCode().value()).as(file).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(file).isNull();
        }
    }
}
