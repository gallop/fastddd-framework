package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 关掉 swagger-ui 页面、只留 knife4j 页面，并且应用配了 context path 和 servlet path：补上的
 * {@code swagger-config} 要在正确的地址上，分组列表里的地址也要带上 context path 和前缀，
 * 否则 knife4j 页面取到了分组却打不开文档。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"springdoc.swagger-ui.enabled=false",
                "server.servlet.context-path=/app",
                "spring.mvc.servlet.path=/api"})
class Knife4jPageWithoutSwaggerUiUnderServletPathTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void theGroupListShouldCarryTheContextPathAndTheServletPath() throws Exception {
        ResponseEntity<String> configResponse = restTemplate.getForEntity(
                "http://localhost:" + port + "/app/api/v3/api-docs/swagger-config", String.class);
        assertThat(configResponse.getStatusCode().value()).as("swagger-config 的状态码").isEqualTo(200);
        JsonNode config = MAPPER.readTree(configResponse.getBody());
        assertThat(config.path("configUrl").asText()).isEqualTo("/app/api/v3/api-docs/swagger-config");

        List<String> groups = new ArrayList<>();
        config.get("urls").forEach(url -> groups.add(url.path("name").asText() + " " + url.path("url").asText()));
        assertThat(groups).containsExactlyInAnyOrder(
                "default /app/api/v3/api-docs/default",
                "fastddd-framework /app/api/v3/api-docs/fastddd-framework",
                "business-api /app/api/v3/api-docs/business-api");
    }

    @Test
    void theKnife4jPageItselfShouldStillBeServed() {
        ResponseEntity<String> page = restTemplate.getForEntity(
                "http://localhost:" + port + "/app/api/doc.html", String.class);

        assertThat(page.getStatusCode().value()).as("knife4j 页面").isEqualTo(200);
        assertThat(page.getBody()).as("是 knife4j 自己的页面，不是别的东西").containsIgnoringCase("knife4j");
    }

    @Test
    void everyGroupAddressInTheListShouldAnswer() {
        for (String group : List.of("default", "fastddd-framework", "business-api")) {
            ResponseEntity<String> response = restTemplate.getForEntity(
                    "http://localhost:" + port + "/app/api/v3/api-docs/" + group, String.class);
            assertThat(response.getStatusCode().value()).as("分组 " + group + " 的文档").isEqualTo(200);
            assertThat(response.getBody()).as("分组 " + group + " 应返回 OpenAPI 文档").contains("\"paths\"");
        }
    }
}
