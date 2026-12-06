package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.gallop.fastddd.web.config.ApiDocuments.KNIFE4J_PAGE_ENTRIES;
import static com.gallop.fastddd.web.config.ApiDocuments.assertClosed;

/**
 * 关掉接口文档后 {@code /doc.html} 一律关闭，应用的静态资源目录里自己也有一个 {@code doc.html} 时也一样：
 * 页面开关开着，接 {@code /doc.html} 的是框架给 knife4j 页面注册的资源映射，读出来是 knife4j 的页面，
 * 不是应用的那个。只按静态资源目录找会以为读到的是应用的页面，于是不去关它。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.openapi.enabled=false")
@AutoConfigureMockMvc
class ApiDocsSwitchedOffWithAnOwnDocHtmlTest {

    private static Path staticDirectory;

    @BeforeAll
    static void putAnOwnDocHtmlIntoAStaticDirectory() {
        try {
            staticDirectory = Files.createTempDirectory("fastddd-own-doc-html-off");
            Files.writeString(staticDirectory.resolve("doc.html"),
                    "<html><body>the application's own page</body></html>", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @AfterAll
    static void removeTheStaticDirectory() throws IOException {
        Files.deleteIfExists(staticDirectory.resolve("doc.html"));
        Files.deleteIfExists(staticDirectory);
    }

    @DynamicPropertySource
    static void useOnlyThatDirectoryForStaticResources(DynamicPropertyRegistry registry) {
        registry.add("spring.web.resources.static-locations", () -> "file:" + staticDirectory.toString().replace('\\', '/') + "/");
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theKnife4jPageShouldBeGone() throws Exception {
        assertClosed(mockMvc, KNIFE4J_PAGE_ENTRIES);
    }
}
