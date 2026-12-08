package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.json;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 关掉 swagger-ui 页面、只留 knife4j 页面：{@code springdoc.swagger-ui.enabled=false} 时 springdoc 不再提供
 * {@code /v3/api-docs/swagger-config}，而 knife4j 页面靠它取分组列表，没有它页面一打开就报
 * 「Knife4j文档请求异常」。这个地址要由框架补上。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "springdoc.swagger-ui.enabled=false",
        "springdoc.swagger-ui.tags-sorter=alpha",
        "springdoc.swagger-ui.operations-sorter=method"})
@AutoConfigureMockMvc
class Knife4jPageWithoutSwaggerUiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void theGroupListOfTheKnife4jPageShouldStillBeServed() throws Exception {
        JsonNode config = json(mockMvc, "/v3/api-docs/swagger-config");

        List<String> groups = new ArrayList<>();
        config.get("urls").forEach(url -> groups.add(url.path("name").asText() + " " + url.path("url").asText()));
        assertThat(groups)
                .as("knife4j 页面从 swagger-config 的 urls 里取分组列表")
                .containsExactlyInAnyOrder(
                        "default /v3/api-docs/default",
                        "fastddd-framework /v3/api-docs/fastddd-framework",
                        "business-api /v3/api-docs/business-api");
        assertThat(config.path("configUrl").asText()).isEqualTo("/v3/api-docs/swagger-config");
        assertThat(config.path("tagsSorter").asText())
                .as("knife4j 页面从 swagger-config 里读排序方式，springdoc.swagger-ui.* 的设置要照常生效")
                .isEqualTo("alpha");
        assertThat(config.path("operationsSorter").asText()).isEqualTo("method");
    }

    @Test
    void documentsAndTheKnife4jPageShouldStillBeServed() throws Exception {
        assertThat(document(mockMvc, "/v3/api-docs/fastddd-framework").has("paths")).isTrue();
        request(mockMvc, "/doc.html").andExpect(status().isOk());
    }

    /**
     * 只补 swagger-config 这一个地址：springdoc 的欢迎控制器（swagger-ui 的入口跳转）不能跟着回来。
     * 以后要是有人为了少写几行改成直接用 {@code SwaggerWelcomeWebMvc}，这条会失败。
     */
    @Test
    void nothingOfSwaggerUiShouldComeBack() throws Exception {
        assertThat(applicationContext.getBeansOfType(SwaggerWelcomeCommon.class)).isEmpty();

        Set<String> patterns = new TreeSet<>();
        applicationContext.getBeansOfType(RequestMappingHandlerMapping.class).values()
                .forEach(mapping -> mapping.getHandlerMethods().keySet()
                        .forEach(info -> patterns.addAll(info.getDirectPaths())));
        assertThat(patterns)
                .as("接口映射里只有 swagger-config，不能有 swagger-ui 的入口")
                .contains("/v3/api-docs/swagger-config")
                .noneMatch(path -> path.contains("swagger-ui"));

        MvcResult entry = request(mockMvc, "/swagger-ui.html").andReturn();
        assertThat(entry.getResponse().getStatus()).as("swagger-ui 的入口地址不再跳转").isGreaterThanOrEqualTo(400);
        assertThat(entry.getResponse().getHeader("Location")).isNull();
        assertThat(request(mockMvc, "/swagger-ui/index.html").andReturn().getResponse().getStatus())
                .as("swagger-ui 的页面不再提供")
                .isNotEqualTo(200);
    }
}
