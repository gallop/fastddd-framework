package com.gallop.fastddd.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.http.server.PathContainer;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.handler.AbstractHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;
import java.util.stream.Stream;

/**
 * 关掉的入口的处理器映射：匹配上的请求直接回 404，响应体是空的。
 *
 * <p>顺序是 {@code Ordered.LOWEST_PRECEDENCE - 2}：排在应用的显式映射（控制器、函数式路由、视图控制器）之后，
 * 紧跟在 Spring Boot 的静态资源映射（{@code Ordered.LOWEST_PRECEDENCE - 1}）之前。应用自己的处理器照常优先，
 * 这里接住的只是那些本来会落到静态资源映射上的请求，也就是 springdoc、knife4j 和框架自己注册的东西。
 * 应用自己注册的 {@code HandlerMapping}（例如没设 order 的 {@code SimpleUrlHandlerMapping}，默认排在最后）落在
 * 这个映射后面，被它先接走；要让应用自己的先接，给它设更靠前的 order。
 *
 * <p>不用 {@code RouterFunction} 做这件事：Spring 6.2 里 {@code RouterFunctionMapping} 的顺序是 -1，排在控制器
 * 前面，用它会盖住应用自己的控制器。
 *
 * @author gallop
 * @since 2026-12-06
 */
final class ClosedApiDocsEntriesHandlerMapping extends AbstractHandlerMapping {

    private static final HttpRequestHandler NOT_FOUND = new ClosedApiDocsEntry();

    private final List<PathPattern> patterns;

    /** 每个入口本身和它下面的所有地址。 */
    ClosedApiDocsEntriesHandlerMapping(List<String> entries) {
        PathPatternParser parser = new PathPatternParser();
        setPatternParser(parser);
        setOrder(Ordered.LOWEST_PRECEDENCE - 2);
        this.patterns = entries.stream()
                .flatMap(entry -> Stream.of(parser.parse(entry), parser.parse(entry + "/**")))
                .toList();
    }

    @Override
    protected Object getHandlerInternal(HttpServletRequest request) {
        PathContainer lookupPath = ServletRequestPathUtils.parseAndCache(request).pathWithinApplication();
        return patterns.stream().anyMatch(pattern -> pattern.matches(lookupPath)) ? NOT_FOUND : null;
    }

    /**
     * 接住关掉的入口的处理器：只回 404，响应体是空的。
     *
     * <p>写成有名字的类：DispatcherServlet 在 DEBUG 级别为每个请求打印 {@code Mapped to <处理器>}，lambda 在
     * 那一行里只是一串 {@code $$Lambda/…}，排查「接口文档为什么是 404」时看不出是谁接的请求。
     */
    private static final class ClosedApiDocsEntry implements HttpRequestHandler {

        @Override
        public void handleRequest(HttpServletRequest request, HttpServletResponse response) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }

        @Override
        public String toString() {
            return "ClosedApiDocsEntry";
        }
    }
}
