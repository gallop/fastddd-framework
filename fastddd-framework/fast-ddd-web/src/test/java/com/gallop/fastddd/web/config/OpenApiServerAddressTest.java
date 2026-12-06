package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.documentRequestedFrom;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 接口文档里的服务器地址跟着请求走：什么都不配置时，springdoc 按请求自己的协议、主机和端口生成一个，
 * swagger-ui 的 Try it out 用的就是当前这个地址，应用换端口、换域名都不受影响。
 *
 * <p>以前框架在文档里写死了 {@code http://localhost:8080}，springdoc 就不再生成，应用不在 8080 端口上时
 * Try it out 把请求发到了那里。文档本身的内容见 {@link OpenApiDocumentServerTest}。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class)
@AutoConfigureMockMvc
class OpenApiServerAddressTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void withoutAConfiguredServerTheDocumentShouldNameTheAddressItWasRequestedFrom() throws Exception {
        assertThat(documentRequestedFrom(mockMvc, "/v3/api-docs/default", "api.example.com", 18494)
                .at("/servers/0/url").asText()).isEqualTo("http://api.example.com:18494");
    }
}
