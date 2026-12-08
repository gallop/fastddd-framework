package com.gallop.fastddd.web;

import com.gallop.fastddd.web.response.ApiResponse;
import com.gallop.fastddd.common.i18n.Messages;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 异常处理集成测试
 * 验证GlobalExceptionHandler能正确处理各种异常并返回统一的ApiResponse格式
 *
 * @author gallop
 * @since 2025-09-01
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ExceptionHandlingIntegrationTest {

    private static Locale originalDefaultLocale;

    /**
     * 消息束基名文件为中文且无 messages_zh.properties：JVM 默认 locale 为非中文时
     * ResourceBundle 回退链会先命中 messages_en（如英文 CI runner 上的
     * "Parameter validation failed"）。固定默认 locale 使下方中文断言在任何
     * runner 上确定（服务器线程与测试同 JVM）。
     */
    @BeforeAll
    static void pinChineseDefaultLocale() {
        originalDefaultLocale = Locale.getDefault();
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
    }

    @AfterAll
    static void restoreDefaultLocale() {
        Locale.setDefault(originalDefaultLocale);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private MessageSource messageSource;

    /**
     * {@link Messages} 持有的 MessageSource 是进程级的静态引用：同一个 JVM 里最后启动的那个 Spring 上下文的会留在里面，
     * 那个实例还会带着它当时在 JVM 默认 locale 下解析过的消息。配置和本类相同的测试类先跑过（spring-test 会复用同一个
     * 上下文），上面固定默认 locale 就管不到那部分缓存，英文 runner 上的断言会看到 "Parameter validation failed"。
     * 所以每个测试方法开始前把它换成本类上下文的那一个。
     */
    @BeforeEach
    void useThisContextsMessages() {
        Messages.setMessageSource(messageSource);
    }

    @Test
    public void shouldHandleBusinessExceptionAndReturnApiResponse() {
        // 测试业务异常处理
        ResponseEntity<ApiResponse> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/business-error", ApiResponse.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(400);
        assertThat(response.getBody().getMessage()).contains("业务异常");
        assertThat(response.getBody().getData()).isNull();
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    public void shouldHandleSystemExceptionAndReturnApiResponse() {
        // 测试系统异常处理
        ResponseEntity<ApiResponse> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/system-error", ApiResponse.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(500);
        assertThat(response.getBody().getMessage()).contains(Messages.get("web.error.runtime"));
        assertThat(response.getBody().getData()).isNull();
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    public void shouldHandleParameterTypeMismatchAndReturnApiResponse() {
        // 测试参数类型不匹配异常处理
        ResponseEntity<ApiResponse> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/param-error?id=invalid", ApiResponse.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(400);
        assertThat(response.getBody().getMessage()).contains(
                Messages.get("web.error.param-type-mismatch", "id", "Integer"));
        assertThat(response.getBody().getData()).isNull();
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    public void shouldHandleValidationExceptionAndReturnApiResponse() {
        // 测试JSR-303验证异常处理
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        // 发送无效的请求体（缺少必填字段）
        String invalidRequestBody = "{\"name\":\"\",\"age\":null}";
        HttpEntity<String> request = new HttpEntity<>(invalidRequestBody, headers);
        
        ResponseEntity<ApiResponse> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/test/validation", request, ApiResponse.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(400);
        // Bean Validation 不承诺多个字段错误的返回顺序，只校验完整语义。
        assertThat(response.getBody().getMessage())
                .contains("参数校验失败", "名称不能为空", "年龄不能为空");
        assertThat(response.getBody().getData()).isNull();
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    public void shouldReturnConsistentApiResponseFormat() {
        // 验证所有异常都返回一致的ApiResponse格式
        ResponseEntity<ApiResponse> businessErrorResponse = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/business-error", ApiResponse.class);
        
        ResponseEntity<ApiResponse> systemErrorResponse = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/system-error", ApiResponse.class);
        
        ResponseEntity<ApiResponse> paramErrorResponse = restTemplate.getForEntity(
                "http://localhost:" + port + "/test/param-error?id=invalid", ApiResponse.class);
        
        // 验证所有响应都有相同的结构
        assertThat(businessErrorResponse.getBody().getCode()).isNotNull();
        assertThat(businessErrorResponse.getBody().getMessage()).isNotNull();
        assertThat(businessErrorResponse.getBody().getTimestamp()).isNotNull();
        
        assertThat(systemErrorResponse.getBody().getCode()).isNotNull();
        assertThat(systemErrorResponse.getBody().getMessage()).isNotNull();
        assertThat(systemErrorResponse.getBody().getTimestamp()).isNotNull();
        
        assertThat(paramErrorResponse.getBody().getCode()).isNotNull();
        assertThat(paramErrorResponse.getBody().getMessage()).isNotNull();
        assertThat(paramErrorResponse.getBody().getTimestamp()).isNotNull();
    }
}
