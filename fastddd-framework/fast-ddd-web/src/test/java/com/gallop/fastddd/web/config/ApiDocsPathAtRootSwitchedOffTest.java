package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 规则 4 的边界：接口文档地址被改成了根地址（{@code springdoc.api-docs.path=/}）。关掉文档时不能去拦「根地址下面的
 * 所有地址」——那就是整个应用。这时文档地址不拦，业务接口照常。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.openapi.enabled=false",
        "springdoc.api-docs.path=/"})
@AutoConfigureMockMvc
class ApiDocsPathAtRootSwitchedOffTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theApplicationShouldNotBeClosed() throws Exception {
        request(mockMvc, "/test/success").andExpect(status().isOk());
        request(mockMvc, "/test/string").andExpect(status().isOk());
    }

    @Test
    void theRootAddressShouldNotBeTouched() throws Exception {
        assertThat(request(mockMvc, "/").andReturn().getResponse().getStatus()).isNotEqualTo(404);
    }
}
