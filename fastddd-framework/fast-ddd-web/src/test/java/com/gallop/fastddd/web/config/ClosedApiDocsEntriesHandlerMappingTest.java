package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link ClosedApiDocsEntriesHandlerMapping} 接住请求后交给的处理器：接住的地址、回什么，由集成测试覆盖
 * （{@code ApiDocsSwitchedOffTest} 等）；这里只看处理器在日志里叫什么。
 *
 * <p>DispatcherServlet 在 DEBUG 级别为每个请求打印 {@code Mapped to <处理器>}。处理器是 lambda 时这一行是
 * 一串 {@code $$Lambda/1234/0x…}，排查「接口文档为什么是 404」时看不出是谁接的请求。
 *
 * @author gallop
 * @since 2026-12-07
 */
class ClosedApiDocsEntriesHandlerMappingTest {

    private final ClosedApiDocsEntriesHandlerMapping mapping =
            new ClosedApiDocsEntriesHandlerMapping(List.of("/v3/api-docs"));

    @Test
    void theHandlerShouldSayWhatItIs() throws Exception {
        // DispatcherServlet 打印的就是这个返回值（HandlerExecutionChain）的 toString
        assertThat(mapping.getHandler(new MockHttpServletRequest("GET", "/v3/api-docs")).toString())
                .contains("ClosedApiDocsEntry")
                .doesNotContain("$$Lambda");
    }
}
