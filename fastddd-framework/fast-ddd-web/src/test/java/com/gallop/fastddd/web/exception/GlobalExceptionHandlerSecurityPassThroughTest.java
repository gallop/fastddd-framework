package com.gallop.fastddd.web.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link GlobalExceptionHandler} 对安全异常的处理契约。
 *
 * <p>没有安全模块时类路径上没有 Spring Security，而 springdoc 要解析每个 {@code @ExceptionHandler}
 * 声明的异常类型（解析不到，接口文档就 500）。所以 {@link GlobalExceptionHandler} 不能在注解里
 * 声明 Spring Security 的异常类型，安全异常由 RuntimeException 兜底方法在运行时按类名识别后原样抛出。
 *
 * @author gallop
 * @since 2026-12-05
 */
class GlobalExceptionHandlerSecurityPassThroughTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/test/security");

    @Test
    void accessDeniedExceptionShouldBeRethrownAsIs() {
        AccessDeniedException denied = new AccessDeniedException("denied");

        assertThatThrownBy(() -> handler.handleRuntimeException(denied, request))
                .as("AccessDeniedException 是 RuntimeException，不能被兜底成 500，要原样抛出")
                .isSameAs(denied);
    }

    @Test
    void authenticationExceptionShouldBeRethrownAsIs() {
        BadCredentialsException authentication = new BadCredentialsException("bad credentials");

        assertThatThrownBy(() -> handler.handleRuntimeException(authentication, request))
                .as("AuthenticationException 同样要原样抛出")
                .isSameAs(authentication);
    }

    @Test
    void securityExceptionWrappedInAnotherExceptionShouldBeHandledAsOrdinaryRuntimeException() {
        CompletionException wrapped = new CompletionException(new AccessDeniedException("wrapped"));

        ResponseEntity<?> response = handler.handleRuntimeException(wrapped, request);

        assertThat(response.getStatusCode())
                .as("被包住的安全异常与 1.1.3 一致，按普通运行时异常兜底").isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void ordinaryRuntimeExceptionShouldBeHandled() {
        ResponseEntity<?> response = handler.handleRuntimeException(new IllegalStateException("boom"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void rethrowSecurityExceptionsShouldKeepRethrowingWhateverItIsGiven() {
        IOException original = new IOException("not a security exception");

        // public 方法自 1.1.3 起就是这个语义，补丁版保持 Java API 与行为兼容
        assertThatThrownBy(() -> handler.rethrowSecurityExceptions(original)).isSameAs(original);
    }

    @Test
    void classFileMustNotReferenceSpringSecurityTypes() throws Exception {
        // 根因守护：类的字节码里一旦出现对 Spring Security 类的引用，没有它的类路径上接口文档就会 500
        try (InputStream classFile = GlobalExceptionHandler.class.getResourceAsStream("GlobalExceptionHandler.class")) {
            assertThat(classFile).as("找不到 GlobalExceptionHandler 的 class 文件").isNotNull();
            assertThat(new String(classFile.readAllBytes(), StandardCharsets.ISO_8859_1))
                    .as("GlobalExceptionHandler 不得引用 org.springframework.security 下的任何类")
                    .doesNotContain("org/springframework/security");
        }
    }
}
