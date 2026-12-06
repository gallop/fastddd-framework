package com.gallop.fastddd.web.config;

import com.example.project.web.docs.ApplicationHandlerMappingsConfiguration;
import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static com.example.project.web.docs.ApplicationHandlerMappingsConfiguration.BODY;
import static com.example.project.web.docs.ApplicationHandlerMappingsConfiguration.IN_DEFAULT_ORDER;
import static com.example.project.web.docs.ApplicationHandlerMappingsConfiguration.IN_FRONT_OF_THE_FRAMEWORK;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 应用自己注册的处理器映射（{@code SimpleUrlHandlerMapping}）接在关掉的入口下面：order 设在框架的拦截前面时
 * 应用优先；不设 order 时它默认排在最后，落在拦截后面，被拦成 404。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.openapi.enabled=false")
@AutoConfigureMockMvc
@Import(ApplicationHandlerMappingsConfiguration.class)
class ApplicationHandlerMappingAtClosedEntryTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theApplicationsMappingInFrontShouldWin() throws Exception {
        mockMvc.perform(get(IN_FRONT_OF_THE_FRAMEWORK))
                .andExpect(status().isOk())
                .andExpect(content().string(BODY));
    }

    @Test
    void theApplicationsMappingInDefaultOrderShouldComeAfterTheFramework() throws Exception {
        assertClosed(mockMvc, IN_DEFAULT_ORDER);
    }
}
