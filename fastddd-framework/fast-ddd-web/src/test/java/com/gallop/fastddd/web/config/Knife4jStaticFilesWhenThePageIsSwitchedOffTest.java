package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.ResponseEntity;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * knife4j 页面开关关着时，框架不注册它的静态文件映射。这些文件照旧由 Spring Boot 自己的静态资源映射提供，
 * 不带缓存时间，和加缓存以前一样。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "fastddd.web.knife4j.enabled=false")
class Knife4jStaticFilesWhenThePageIsSwitchedOffTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    /** 类路径上 knife4j 的一个脚本文件（文件名带内容哈希，不写死）。 */
    private static String scriptOnTheClasspath() throws IOException {
        Resource[] scripts = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:META-INF/resources/webjars/js/app.*.js");
        assertThat(scripts).isNotEmpty();
        String url = scripts[0].getURL().toString();
        return "/" + url.substring(url.indexOf("webjars/"));
    }

    @Test
    void theStaticFilesShouldBeServedWithoutACachingTime() throws IOException {
        ResponseEntity<String> script = restTemplate.getForEntity("http://localhost:" + port + scriptOnTheClasspath(),
                String.class);

        assertThat(script.getStatusCode().value()).isEqualTo(200);
        assertThat(script.getHeaders().getCacheControl()).isNull();
    }
}
