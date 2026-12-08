package com.gallop.fastddd.web.exception;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全异常必须先于兜底处理被原样透出：控制器抛出的 {@link AccessDeniedException}、
 * {@link BadCredentialsException} 不能被 {@link GlobalExceptionHandler} 的 RuntimeException 兜底吞成 500，
 * 要留给 Spring Security 的 {@code ExceptionTranslationFilter} 产出 403/401。
 *
 * <p>本测试上下文没有启用安全过滤链（{@code TestApplication} 排除了 {@code SecurityAutoConfiguration}），
 * 所以断言的是“异常没有被任何 @ExceptionHandler 处理，原样从请求处理中抛出”。
 * 带安全过滤链时的 403 结果由 {@code fast-ddd-security-starter} 的 {@code SecurityIntegrationTest} 覆盖。
 *
 * <p>应用自己写了异常处理器时谁优先，见 {@link ApplicationAdvicePrecedenceTest}。
 *
 * @author gallop
 * @since 2026-12-05
 */
@SpringBootTest(classes = TestApplication.class)
@AutoConfigureMockMvc
class SecurityExceptionPassThroughTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void accessDeniedExceptionShouldNotBeHandledByFallbackHandlers() {
        Throwable thrown = catchThrowable(() -> mockMvc.perform(get("/test/security/access-denied")));

        assertThat(thrown)
                .as("AccessDeniedException 不能被兜底处理成 500，必须原样抛出交给安全过滤链")
                .isNotNull()
                .hasRootCauseInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("denied in test");
    }

    @Test
    void authenticationExceptionShouldNotBeHandledByFallbackHandlers() {
        Throwable thrown = catchThrowable(() -> mockMvc.perform(get("/test/security/authentication")));

        assertThat(thrown)
                .as("AuthenticationException 不能被兜底处理成 500，必须原样抛出交给安全过滤链")
                .isNotNull()
                .hasRootCauseInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("bad credentials in test");
    }

    @Test
    void securityExceptionWrappedInAnotherExceptionShouldBeHandledAsOrdinaryRuntimeException() throws Exception {
        // 与 1.1.3 一致：兜底处理器只看异常本身，不沿 cause 链识别安全异常
        mockMvc.perform(get("/test/security/access-denied-wrapped"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500));
    }
}
