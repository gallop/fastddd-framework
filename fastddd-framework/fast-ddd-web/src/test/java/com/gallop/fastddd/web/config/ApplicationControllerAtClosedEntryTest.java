package com.gallop.fastddd.web.config;

import com.example.project.web.docs.DocHtmlController;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4：应用自己的控制器映射在关掉的入口上（这里是 knife4j 页面关着时的 {@code /doc.html}）。框架只拦
 * springdoc、knife4j 和它自己注册的东西，应用的控制器照常优先。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = {TestApplication.class, DocHtmlController.class},
        properties = "fastddd.web.knife4j.enabled=false")
@AutoConfigureMockMvc
class ApplicationControllerAtClosedEntryTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theApplicationsControllerShouldWin() throws Exception {
        mockMvc.perform(get("/doc.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("the application's own controller")));
    }
}
