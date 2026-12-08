package com.gallop.fastddd.web.advice;

import com.gallop.fastddd.web.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.converter.yaml.MappingJackson2YamlHttpMessageConverter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SmartResponseAdvice#beforeBodyWrite} 按选中的消息转换器决定是否包装：
 * 选中的是只能写字符串的 StringHttpMessageConverter 时不包装。
 *
 * <p>开启响应包装后，返回 String 的接口如果客户端要求 text/plain 等类型，选中的是
 * StringHttpMessageConverter：它只能写字符串，写不了 ApiResponse 对象，接口 500。
 *
 * @author gallop
 * @since 2026-12-06
 */
class SmartResponseAdviceSelectedConverterTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    private final SmartResponseAdvice advice = new SmartResponseAdvice();

    @Test
    void bodyShouldBeReturnedAsIsWhenTheSelectedConverterCanOnlyWriteStrings() {
        // 返回 String 的接口遇到 text/plain、text/html，或者带 +json 后缀的类型时，选中的是
        // StringHttpMessageConverter（框架自带的 Jackson 转换器只认 application/json）
        Object body = "Hello";

        assertThat(advice.beforeBodyWrite(body, null, MediaType.TEXT_PLAIN, StringHttpMessageConverter.class, null, null))
                .as("text/plain 由 StringHttpMessageConverter 按原始类型写出，不能换成信封对象")
                .isSameAs(body);
        assertThat(advice.beforeBodyWrite(body, null, MediaType.TEXT_HTML, StringHttpMessageConverter.class, null, null))
                .isSameAs(body);
        assertThat(advice.beforeBodyWrite(body, null, PROBLEM_JSON, StringHttpMessageConverter.class, null, null))
                .isSameAs(body);
    }

    @Test
    void bodyShouldBeReturnedAsIsWhenTheSelectedConverterIsASubclassOfTheStringConverter() {
        Object body = "Hello";

        assertThat(advice.beforeBodyWrite(body, null, MediaType.TEXT_PLAIN, ExtendedStringConverter.class, null, null))
                .as("StringHttpMessageConverter 的子类同样只能写字符串")
                .isSameAs(body);
    }

    @Test
    void bodyShouldBeWrappedWhenAJsonConverterIsSelected() {
        Object wrapped = advice.beforeBodyWrite("Hello", null, MediaType.APPLICATION_JSON,
                MappingJackson2HttpMessageConverter.class, null, null);

        assertThat(wrapped).isInstanceOf(ApiResponse.class);
        assertThat(((ApiResponse<?>) wrapped).getData()).isEqualTo("Hello");
    }

    @Test
    void bodyShouldBeWrappedWhateverTheContentTypeWhenTheSelectedConverterCanWriteTheEnvelope() {
        // 只看选中的转换器是不是 StringHttpMessageConverter，不看 Content-Type：选中的不是它时行为就和
        // 原来一样，非 JSON 的类型也照常包装（例如 Spring 自带的 YAML 转换器把信封写成 YAML）
        Object asYaml = advice.beforeBodyWrite("Hello", null, MediaType.parseMediaType("application/yaml"),
                MappingJackson2YamlHttpMessageConverter.class, null, null);
        Object asText = advice.beforeBodyWrite("Hello", null, MediaType.TEXT_PLAIN,
                MappingJackson2HttpMessageConverter.class, null, null);

        assertThat(asYaml).isInstanceOf(ApiResponse.class);
        assertThat(asText).as("把 text/plain 也交给 JSON 转换器时，信封写得进去，照常包装").isInstanceOf(ApiResponse.class);
    }

    /** StringHttpMessageConverter 的子类。 */
    private static class ExtendedStringConverter extends StringHttpMessageConverter {
    }
}
