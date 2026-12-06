package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.json;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 内置的 {@code openapi} profile：应用能正常启动（没有互相矛盾的配置），三个分组都能打开，分组列表里正好是框架的
 * 三个分组，knife4j 的增强带着 profile 里的界面设置生效。
 *
 * <p>以前这个 profile 激活后所有文档地址都是 500：它把 {@code knife4j.enable} 打开，而 knife4j 4.5.0 的增强在
 * springdoc 2.8 下不能运行（#18 修）；同一批设置用两种写法各写了一遍，值还不一样；{@code springdoc.group-configs}
 * 把分组重复定义了一遍（不起作用）；{@code springdoc.swagger-ui.config-url} 让两个页面都取不到分组列表。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class)
@ActiveProfiles("openapi")
@AutoConfigureMockMvc
class OpenApiProfileTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Knife4jProperties properties;

    @Test
    void everyFrameworkGroupShouldBeServed() throws Exception {
        for (String group : List.of("default", "fastddd-framework", "business-api")) {
            assertThat(document(mockMvc, "/v3/api-docs/" + group).has("paths")).as(group + " 分组").isTrue();
        }
        mockMvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
    }

    @Test
    void theGroupListShouldNameExactlyTheFrameworkGroups() throws Exception {
        JsonNode config = json(mockMvc, "/v3/api-docs/swagger-config");

        List<String> groups = new ArrayList<>();
        config.get("urls").forEach(url -> groups.add(url.path("name").asText()));
        assertThat(groups).as("两个页面都从这个列表取分组")
                .containsExactlyInAnyOrder("default", "fastddd-framework", "business-api");
    }

    @Test
    void swaggerUiShouldStillOpen() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/swagger-ui/index.html")));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void theKnife4jPageShouldOpen() throws Exception {
        assertThat(request(mockMvc, "/doc.html").andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void theProfileShouldNotPinAServerAddress() throws Exception {
        // 以前 profile 里写死了 http://localhost:8080：应用不在 8080 端口上时，swagger-ui 的 Try it out 发不到自己的接口。
        // 现在不写，springdoc 按请求自己的地址生成一个（MockMvc 的请求地址是 http://localhost）。
        assertThat(document(mockMvc, "/v3/api-docs/default").at("/servers/0/url").asText())
                .isEqualTo("http://localhost");
    }

    @Test
    void theProfileSettingsShouldReachTheDocuments() throws Exception {
        JsonNode settings = document(mockMvc, "/v3/api-docs/default").at("/x-openapi/x-setting");

        assertThat(settings.path("enableVersion").asBoolean()).isTrue();
        assertThat(settings.path("enableFooter").asBoolean(true)).isFalse();
        assertThat(settings.path("enableFooterCustom").asBoolean()).isTrue();
        assertThat(settings.path("footerCustomContent").asText())
                .isEqualTo("Copyright © 2026 FastDDD Contributors · Apache-2.0");
        assertThat(settings.path("enableDynamicParameter").asBoolean()).isTrue();
        assertThat(settings.path("enableOpenApi").asBoolean(true)).isFalse();
        assertThat(settings.path("enableHomeCustom").asBoolean()).isTrue();
        assertThat(settings.path("homeCustomPath").asText()).isEqualTo("classpath:markdown/home.md");
        assertThat(settings.path("enableSearch").asBoolean(false)).as("没写的项按 knife4j 页面的默认值").isTrue();
    }

    @Test
    void theProfileShouldLeaveTheShieldAndTheBasicAuthOff() {
        assertThat(properties.isEnhance()).isTrue();
        assertThat(properties.isProduction()).isFalse();
        assertThat(properties.getBasic().isEnable()).isFalse();
    }
}
