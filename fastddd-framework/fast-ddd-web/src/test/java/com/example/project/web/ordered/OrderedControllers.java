package com.example.project.web.ordered;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟业务项目里用 {@code @ApiSupport(order = …)} 指定接口排序的几个控制器。
 *
 * <p>只由 knife4j 相关测试显式引入（{@link TestComponent} 让它不会被组件扫描注册）。
 *
 * <p>这几个控制器的 {@code @Tag} 都带 {@code description}：springdoc 只给带 description 的 {@code @Tag}
 * 在文档顶层生成 tag 对象，而 knife4j 页面只从顶层 tag 上读 {@code x-order}。
 *
 * @author gallop
 * @since 2026-12-06
 */
public final class OrderedControllers {

    private OrderedControllers() {
    }

    @Tag(name = "ordered-first", description = "排在第一")
    @ApiSupport(author = "someone", order = 1)
    @TestComponent
    @RestController
    public static class FirstController {

        @GetMapping("/ordered/first")
        public Map<String, String> first() {
            return Map.of("order", "1");
        }
    }

    @Tag(name = "ordered-second", description = "排在第二")
    @ApiSupport(order = 2)
    @TestComponent
    @RestController
    public static class SecondController {

        @GetMapping("/ordered/second")
        public Map<String, String> second() {
            return Map.of("order", "2");
        }
    }

    /** 没有写 {@code @ApiSupport} 的控制器。 */
    @Tag(name = "ordered-plain", description = "没有指定排序")
    @TestComponent
    @RestController
    public static class PlainController {

        @GetMapping("/ordered/plain")
        public Map<String, String> plain() {
            return Map.of("order", "none");
        }
    }

    /** {@code @Tag} 写在接口上的控制器。 */
    @Tag(name = "ordered-via-interface", description = "tag 写在接口上")
    public interface DescribedByInterface {
    }

    @ApiSupport(order = 3)
    @TestComponent
    @RestController
    public static class InterfaceTaggedController implements DescribedByInterface {

        @GetMapping("/ordered/via-interface")
        public Map<String, String> viaInterface() {
            return Map.of("order", "3");
        }
    }
}
