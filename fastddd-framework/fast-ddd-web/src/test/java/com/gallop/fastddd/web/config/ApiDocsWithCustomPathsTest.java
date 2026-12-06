package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.document;
import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 自定义了接口文档地址和 swagger-ui 地址、文档开着：框架不拦截任何地址，一切照常；
 * knife4j 页面读不了自定义的文档地址，这时给一条警告。
 *
 * @author gallop
 * @since 2026-12-06
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(classes = TestApplication.class, properties = {
        "springdoc.api-docs.path=/openapi.json",
        "springdoc.swagger-ui.path=/docs/ui.html"})
@AutoConfigureMockMvc
class ApiDocsWithCustomPathsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theDocumentsAndSwaggerUiShouldStayWhereTheyWereConfigured() throws Exception {
        assertThat(document(mockMvc, "/openapi.json").has("paths")).isTrue();
        assertThat(document(mockMvc, "/openapi.json/default").has("paths")).isTrue();
        mockMvc.perform(get("/openapi.json.yaml")).andExpect(status().isOk());

        mockMvc.perform(get("/docs/ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/docs/swagger-ui/index.html")));
        mockMvc.perform(get("/docs/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void nothingShouldBeInterceptedWhileTheDocumentsAreOn() throws Exception {
        assertThat(request(mockMvc, "/v3/api-docs").andReturn().getResponse().getStatus())
                .as("默认地址现在只是个普通地址，不归这里管")
                .isNotEqualTo(404);
        assertThat(request(mockMvc, "/swagger-ui.html").andReturn().getResponse().getStatus()).isNotEqualTo(404);
        assertThat(request(mockMvc, "/doc.html").andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void theKnife4jPageLimitationShouldBeLogged(CapturedOutput output) {
        assertThat(output).contains("knife4j 页面").contains("/openapi.json");
    }
}
