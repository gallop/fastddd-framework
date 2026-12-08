package com.example.project.web.docs;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模拟业务项目自己的 {@code /doc.html} 接口。
 *
 * <p>放在 {@code com.gallop.fastddd.web} 之外：那个包下的配置类都会被 {@code FastDddWebAutoConfiguration}
 * 的组件扫描注册进每个测试的上下文。只由用到它的测试显式引入。
 *
 * @author gallop
 * @since 2026-12-06
 */
@TestComponent
@RestController
public class DocHtmlController {

    @GetMapping("/doc.html")
    public String docHtml() {
        return "the application's own controller";
    }
}
