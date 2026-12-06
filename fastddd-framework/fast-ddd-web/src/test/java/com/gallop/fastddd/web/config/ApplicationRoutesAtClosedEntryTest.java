package com.gallop.fastddd.web.config;

import com.example.project.web.docs.ApplicationRoutesConfiguration;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：应用自己也声明了函数式路由（{@code RouterFunction}），其中一条盖住了接口文档的默认地址。框架的拦截排在
 * 应用所有的显式映射之后，所以应用的这条路由照常生效；它没盖住的（别的方法、别的地址）仍然是 404。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, ApplicationRoutesConfiguration.class},
        properties = "fastddd.web.openapi.enabled=false")
@AutoConfigureMockMvc
class ApplicationRoutesAtClosedEntryTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theApplicationsRouteShouldWin() throws Exception {
        mockMvc.perform(get("/v3/api-docs/anything"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("application route")));
    }

    @Test
    void whatTheApplicationsRouteDoesNotCoverShouldStillBeClosed() throws Exception {
        assertClosed(mockMvc, "/v3/api-docs.yaml");
        assertThat(mockMvc.perform(post("/v3/api-docs/anything")).andReturn().getResponse().getStatus())
                .as("应用的路由只声明了 GET")
                .isEqualTo(404);
    }

    @Test
    void theApplicationsOtherRouteShouldKeepWorking() throws Exception {
        mockMvc.perform(get("/application-route"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("application route")));
    }
}
