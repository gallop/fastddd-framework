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
 * 规则 2：生产屏蔽写 knife4j 自己的写法（{@code knife4j.production=true}），没写 {@code knife4j.enable}。
 * 屏蔽本身由 knife4j 的过滤器做，一直有效；现在增强也跟着自动打开，框架的 {@link Knife4jProperties} 报告的
 * 是生效后的值。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "knife4j.production=true")
class Knife4jNativeSpellingWithoutEnableSwitchTest {

    private static final String SHIELD = "You do not have permission to access this page";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private Environment environment;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void theEnhancementShouldBeSwitchedOnByTheShield() {
        assertThat(environment.getProperty("knife4j.enable")).isEqualTo("true");
        assertThat(properties.isEnhance()).isTrue();
        assertThat(properties.isProduction()).isTrue();
    }

    @Test
    void theShieldShouldWork() {
        ResponseEntity<String> page = restTemplate.getForEntity("http://localhost:" + port + "/doc.html", String.class);

        assertThat(page.getStatusCode().value()).isEqualTo(200);
        assertThat(page.getBody()).isEqualTo(SHIELD);
    }
}
