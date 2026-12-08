package com.gallop.fastddd.consumer.security.nodb;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 默认白名单里的 {@code /webjars/**}（issue #9）。
 *
 * <p>knife4j 的 {@code doc.html} 从 {@code /webjars/**} 加载 js、css。消费者没有配置
 * {@code fastddd.security.http.permit-all-paths} 时，这个路径必须不需要 token，否则文档页白屏。
 * 夹具文件放在 {@code src/test/resources/META-INF/resources/webjars/} 下，由 Boot 的静态资源映射提供。
 */
@SpringBootTest(classes = SecurityNoDatabaseConsumerTest.App.class)
@AutoConfigureMockMvc
class DefaultWhitelistConsumerTest {

    private static final String PROBE =
            "// FastDDD consumer probe standing in for a webjars static resource";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void webJarsResourceIsServedWithoutToken() throws Exception {
        mockMvc.perform(get("/webjars/fastddd-consumer-probe/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(PROBE));
    }
}
