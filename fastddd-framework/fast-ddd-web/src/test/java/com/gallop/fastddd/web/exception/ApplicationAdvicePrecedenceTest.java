package com.gallop.fastddd.web.exception;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 应用自己的异常处理器优先于框架：应用按常见写法声明一个不标 {@code @Order} 的
 * {@code @RestControllerAdvice} 并专门处理 {@link AccessDeniedException} 时，
 * 必须由应用的处理方法产出响应，框架不能抢先接管。
 *
 * <p>真实应用里，应用的 advice 注册在框架自动配置之前，所以同为默认顺序时先被求值。
 * 这里把应用的 advice 列在 {@code @SpringBootTest(classes = ...)} 的第一位来还原这个先后。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = {ApplicationAdvicePrecedenceTest.AppAccessDeniedAdvice.class, TestApplication.class})
@AutoConfigureMockMvc
class ApplicationAdvicePrecedenceTest {

    @Autowired
    private MockMvc mockMvc;

    /** 模拟应用自己的异常处理器。标 {@code @TestConfiguration} 是为了不被其他测试上下文的组件扫描捡到。 */
    @TestConfiguration(proxyBeanMethods = false)
    @RestControllerAdvice
    static class AppAccessDeniedAdvice {

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("source", "application-advice"));
        }
    }

    @Test
    void applicationAdviceShouldHandleSecurityExceptionsItDeclares() throws Exception {
        mockMvc.perform(get("/test/security/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.source").value("application-advice"));
    }

    @Test
    void frameworkShouldStillHandleExceptionsTheApplicationDoesNot() throws Exception {
        mockMvc.perform(get("/test/system-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500));
    }
}
