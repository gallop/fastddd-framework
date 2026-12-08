package com.gallop.fastddd.web.openapi;

import com.example.project.web.ShopOrderController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口文档分组的内容：{@code business-api} 要能看到应用自己 {@code /api/**} 下的接口，
 * 同时不能混进框架自带的接口（例如安全模块的 {@code AuthController}）。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = {TestApplication.class, ShopOrderController.class})
@AutoConfigureMockMvc
class OpenApiGroupingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void businessGroupShouldContainTheApiEndpointsOfTheApplication() throws Exception {
        assertThat(pathsOf("business-api"))
                .as("应用自己的接口在 /api/** 下，business-api 分组里必须能看到")
                .contains("/api/orders/{id}");
    }

    @Test
    void businessGroupShouldNotContainFrameworkEndpoints() throws Exception {
        assertThat(pathsOf("business-api"))
                .as("框架自带的控制器也在 /api/** 下，不能混进 business-api")
                .doesNotContain("/api/auth/probe");
    }

    @Test
    void frameworkGroupShouldContainFrameworkEndpointsButNotTheOnesOfTheApplication() throws Exception {
        assertThat(pathsOf("fastddd-framework"))
                .contains("/api/auth/probe")
                .doesNotContain("/api/orders/{id}");
    }

    private Set<String> pathsOf(String group) throws Exception {
        // 和 knife4j 页面一样，请求带分组名的地址
        String body = mockMvc.perform(get("/v3/api-docs/" + group))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode paths = new ObjectMapper().readTree(body).get("paths");
        assertThat(paths).as(group + " 分组的文档里应有 paths").isNotNull();
        Set<String> names = new TreeSet<>();
        paths.fieldNames().forEachRemaining(names::add);
        return names;
    }

    /** 模拟框架自带的控制器：类在框架的包（{@code com.gallop.fastddd.web} 下），路径在 {@code /api/**} 里。 */
    @TestConfiguration(proxyBeanMethods = false)
    @RestController
    static class FrameworkProbeController {

        @GetMapping("/api/auth/probe")
        public Map<String, String> probe() {
            return Map.of("source", "framework");
        }
    }
}
