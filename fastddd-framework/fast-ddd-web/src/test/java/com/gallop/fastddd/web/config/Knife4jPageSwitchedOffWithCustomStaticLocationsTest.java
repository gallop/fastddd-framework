package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;

/**
 * 应用改了静态资源目录（里面没有 {@code classpath:/META-INF/resources/}），knife4j 页面开关又关着：框架给 knife4j
 * 页面注册的资源映射不注册了，Spring Boot 的静态资源映射在这些目录里也找不到 {@code doc.html}。没人接这个地址，
 * 它会落到全局异常处理里被兜成 500。所以判断要不要关 {@code /doc.html} 时，静态资源目录之外还要看一眼
 * {@code META-INF/resources}：knife4j 的页面在那儿就关掉，回 404。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = {
        "fastddd.web.knife4j.enabled=false",
        "spring.web.resources.static-locations=classpath:/static/"})
@AutoConfigureMockMvc
class Knife4jPageSwitchedOffWithCustomStaticLocationsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }
}
