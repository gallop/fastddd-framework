package com.gallop.fastddd.web.advice;

import org.junit.jupiter.api.Test;
import org.springdoc.webmvc.api.MultipleOpenApiWebMvcResource;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springdoc.webmvc.ui.SwaggerConfigResource;
import org.springframework.core.MethodParameter;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link ResponseWrapPredicate} 排除规则的回归测试。
 *
 * <p>原始响应体（byte[]）和 springdoc 自己的文档端点不能被 ApiResponse 信封包装：
 * 包装后 {@code ByteArrayHttpMessageConverter} 写不了信封对象，接口会直接 500。
 *
 * @author gallop
 * @since 2026-12-05
 */
class ResponseWrapPredicateTest {

    @SuppressWarnings("unused")
    static class SampleController {

        public byte[] bytes() {
            return null;
        }

        public int[] counters() {
            return null;
        }

        public String text() {
            return null;
        }

        public Map<String, Object> attributes() {
            return null;
        }
    }

    @Test
    void shouldNotWrapByteArray() throws Exception {
        assertThat(ResponseWrapPredicate.shouldWrap(returnType(SampleController.class, "bytes")))
                .as("byte[] 是原始响应体，不能被包装").isFalse();
    }

    @Test
    void shouldStillWrapOtherPrimitiveArrays() throws Exception {
        assertThat(ResponseWrapPredicate.shouldWrap(returnType(SampleController.class, "counters")))
                .as("排除规则只针对 byte[]，其他数组仍按原约定包装").isTrue();
    }

    @Test
    void shouldStillWrapOrdinaryStringAndMap() throws Exception {
        assertThat(ResponseWrapPredicate.shouldWrap(returnType(SampleController.class, "text"))).isTrue();
        assertThat(ResponseWrapPredicate.shouldWrap(returnType(SampleController.class, "attributes"))).isTrue();
    }

    @Test
    void shouldNotWrapSpringdocApiDocsEndpoint() throws Exception {
        Method openapiJson = OpenApiWebMvcResource.class.getMethod(
                "openapiJson", HttpServletRequest.class, String.class, Locale.class);

        assertThat(ResponseWrapPredicate.shouldWrap(new MethodParameter(openapiJson, -1)))
                .as("springdoc 的 /v3/api-docs 端点").isFalse();
    }

    @Test
    void shouldNotWrapSpringdocSwaggerConfigEndpoint() throws Exception {
        Method openapiJson = SwaggerConfigResource.class.getMethod("openapiJson", HttpServletRequest.class);

        assertThat(ResponseWrapPredicate.shouldWrap(new MethodParameter(openapiJson, -1)))
                .as("springdoc 的 /v3/api-docs/swagger-config 端点（返回 Map，只能按所在类排除）").isFalse();
    }

    @Test
    void shouldNotWrapSpringdocGroupedApiDocsEndpoint() throws Exception {
        // knife4j 实际访问的是带分组名的 /v3/api-docs/{group}，由 springdoc 的另一个控制器处理
        Method openapiJson = MultipleOpenApiWebMvcResource.class.getMethod(
                "openapiJson", HttpServletRequest.class, String.class, String.class, Locale.class);

        assertThat(ResponseWrapPredicate.shouldWrap(new MethodParameter(openapiJson, -1)))
                .as("springdoc 的 /v3/api-docs/{group} 端点").isFalse();
    }

    private static MethodParameter returnType(Class<?> controllerClass, String methodName) throws Exception {
        return new MethodParameter(controllerClass.getDeclaredMethod(methodName), -1);
    }
}
