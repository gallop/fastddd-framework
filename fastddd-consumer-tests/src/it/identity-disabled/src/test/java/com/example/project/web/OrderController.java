package com.example.project.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟业务项目自己的控制器：类在项目的包（不是 {@code com.gallop.fastddd}，{@code init-project} 生成的项目
 * 默认在 {@code com.gallop.project} 下），路径在 {@code /api/**} 里。
 *
 * <p>只由 {@code BusinessApiGroupConsumerTest} 显式引入。
 *
 * @author gallop
 * @since 2026-12-06
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @GetMapping("/{id}")
    public Map<String, Object> getOrder(@PathVariable Long id) {
        return Map.of("id", id);
    }
}
