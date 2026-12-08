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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 应用自己的静态资源里有一个 {@code doc.html}：关掉 knife4j 页面只关 knife4j 的，应用自己的这个页面照常提供。
 *
 * @author gallop
 * @since 2026-12-06
 */
@SpringBootTest(classes = TestApplication.class, properties = "fastddd.web.knife4j.enabled=false")
@AutoConfigureMockMvc
class ApplicationOwnDocHtmlTest {

    private static final String OWN_PAGE = "<html><body>the application's own page</body></html>";

    private static Path staticDirectory;

    @BeforeAll
    static void putAnOwnDocHtmlIntoAStaticDirectory() {
        // 目录名里故意带上 knife4j：应用自己的页面放在名字里有 knife4j 的目录下（例如项目叫 knife4j-demo），
        // 不能因此被当成 knife4j 的页面

        try {
            staticDirectory = Files.createTempDirectory("fastddd-own-doc-html-in-a-knife4j-demo");
            Files.writeString(staticDirectory.resolve("doc.html"), OWN_PAGE, StandardCharsets.UTF_8);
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
    void theApplicationsOwnPageShouldStillBeServed() throws Exception {
        mockMvc.perform(get("/doc.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(OWN_PAGE));
    }
}
