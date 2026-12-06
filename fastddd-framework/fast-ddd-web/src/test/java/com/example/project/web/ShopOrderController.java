package com.example.project.web;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟业务项目自己的控制器：类在项目的包（不是 {@code com.gallop.fastddd}）下，路径在 {@code /api/**} 里。
 *
 * <p>只由 {@code OpenApiGroupingTest} 显式引入，不参与其他测试的上下文：
 * {@link TestComponent} 让它不会被组件扫描注册。
 *
 * @author gallop
 * @since 2026-12-05
 */
@RestController
@TestComponent
@RequestMapping("/api/orders")
public class ShopOrderController {

    @GetMapping("/{id}")
    public Map<String, Object> getOrder(@PathVariable Long id) {
        return Map.of("id", id);
    }
}
