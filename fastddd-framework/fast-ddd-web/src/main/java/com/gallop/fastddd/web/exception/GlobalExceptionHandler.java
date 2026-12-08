package com.gallop.fastddd.web.exception;

import com.gallop.fastddd.common.exception.BusinessException;
import com.gallop.fastddd.common.exception.SystemException;
import com.gallop.fastddd.common.i18n.Messages;
import com.gallop.fastddd.web.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 统一处理应用程序中的各种异常，返回统一的响应格式
 *
 * <p>WEB-001：CommandValidationException（fast-ddd-application optional 类）的专门处理已抽离至
 * {@link CqrsExceptionAdvice}，该 advice 带 {@code @ConditionalOnClass(CommandValidationException.class)}，
 * 仅在 classpath 存在 application 时装配。本类不再持有对 application 包任何类型的引用，
 * 故 fast-ddd-web 可在无 fast-ddd-application 的 classpath 下启动。
 *
 * <p>Spring Security 异常（spring-boot-starter-security 是 optional 依赖）的透传保留在本类：
 * 由 {@link #handleRuntimeException} 在运行时按类名识别后原样抛出。本类不在注解或签名里引用任何
 * Spring Security 的类型：否则类路径上没有它时，springdoc 解析 {@code @ExceptionHandler} 声明的
 * 异常类型会失败，接口文档返回 500。
 *
 * @author FastDDD Framework Team
 * @version 1.0.0-jdk21 - WEB-001 抽离 CQRS 异常处理至 CqrsExceptionAdvice
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Spring Security 的两个异常基类，只记录类名。
     *
     * <p>fast-ddd-web 对 Spring Security 是 optional 依赖，本类不能在注解或签名里引用这些类型
     * （原因见类注释），所以按类名沿继承链判断。
     */
    private static final Set<String> SECURITY_EXCEPTION_TYPES = Set.of(
            "org.springframework.security.access.AccessDeniedException",
            "org.springframework.security.core.AuthenticationException");

    /**
     * 处理业务异常
     *
     * <p>{@link BusinessException} 有两类构造器：
     * <ul>
     *   <li>{@code (Integer, String)} 等 —— {@code errorCode} 有值，{@code code} 为 null；</li>
     *   <li>{@code (String code, String message)} —— {@code code} 有值（语义化字符串错误码），
     *       <strong>{@code errorCode 为 null</strong>。</li>
     * </ul>
     * 历史实现假定 {@code errorCode} 恒非空并直接 {@code e.getErrorCode().toString()}，对后者会 NPE，
     * 导致原始业务码丢失、异常漏成 500/401。此处 null-safe 兜底，并透传 {@code code} 到响应 {@code errCode}。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e, HttpServletRequest request) {
        log.warn("Business exception occurred: {} at {}", e.getMessage(), request.getRequestURI());
        // errorCode 可能为 null（(String,String) 构造器）；null 时业务异常默认 400 BAD_REQUEST。
        HttpStatus httpStatus = resolveHttpStatus(e.getErrorCode());
        // errCode 透传语义化字符串 code（前端可据此精确分支）；(Integer,String) 构造器 code=null → 字段不输出。
        ApiResponse<Void> response = ApiResponse.failure(httpStatus.value(), e.getCode(), e.getMessage());
        return ResponseEntity.status(httpStatus).body(response);
    }

    /**
     * 由 BusinessException.errorCode 推导 HTTP 状态码（null-safe）。
     * <p>null 或非 404/500 的值一律归 400（业务异常本质是客户端可处理）。
     */
    private HttpStatus resolveHttpStatus(Integer errorCode) {
        if (errorCode == null) {
            return HttpStatus.BAD_REQUEST;
        }
        switch (errorCode) {
            case 404:
                return HttpStatus.NOT_FOUND;
            case 500:
                return HttpStatus.INTERNAL_SERVER_ERROR;
            case 400:
            default:
                return HttpStatus.BAD_REQUEST;
        }
    }
    
    /**
     * 处理系统异常
     */
    @ExceptionHandler(SystemException.class)
    public ResponseEntity<ApiResponse<Void>> handleSystemException(SystemException e, HttpServletRequest request) {
        log.error("System exception occurred: {} at {}", e.getMessage(), request.getRequestURI(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(e.getErrorCode(), e.getMessage()));
    }
    
    /**
     * 处理参数校验异常（@Valid注解）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException e, HttpServletRequest request) {
        log.warn("Validation exception occurred at {}", request.getRequestURI());
        
        List<String> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());
        
        String message = String.join("; ", errors);
        return ResponseEntity.badRequest()
                .body(ApiResponse.failure(400, Messages.get("web.error.param-validation", message)));
    }
    
    /**
     * 处理绑定异常
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Void>> handleBindException(BindException e, HttpServletRequest request) {
        log.warn("Bind exception occurred at {}", request.getRequestURI());
        
        List<String> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());
        
        String message = String.join("; ", errors);
        return ResponseEntity.badRequest()
                .body(ApiResponse.failure(400, Messages.get("web.error.param-bind", message)));
    }
    
    /**
     * 处理参数类型不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        log.warn("Type mismatch exception occurred at {}: {}", request.getRequestURI(), e.getMessage());
        
        String message = Messages.get("web.error.param-type-mismatch",
                e.getName(),
                e.getRequiredType() != null ? e.getRequiredType().getSimpleName() : Messages.get("web.error.param-type-unknown"));
        
        return ResponseEntity.badRequest()
                .body(ApiResponse.failure(400, message));
    }
    
    /**
     * 处理IllegalArgumentException
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgumentException(IllegalArgumentException e, HttpServletRequest request) {
        log.warn("Illegal argument exception occurred at {}: {}", request.getRequestURI(), e.getMessage());
        return ResponseEntity.badRequest()
                .body(ApiResponse.failure(400, Messages.get("web.error.illegal-argument", e.getMessage())));
    }
    
    /**
     * 处理IllegalStateException
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalStateException(IllegalStateException e, HttpServletRequest request) {
        log.error("Illegal state exception occurred at {}: {}", request.getRequestURI(), e.getMessage(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(500, Messages.get("web.error.illegal-state", e.getMessage())));
    }
    
    /**
     * 处理运行时异常。
     *
     * <p>安全异常必须先于这里的兜底被原样抛出：方法安全拒绝（{@code @PreAuthorize} 抛出的
     * AccessDeniedException）和认证异常都是 RuntimeException，一旦被兜底成 500，就轮不到
     * Spring Security 的 {@code ExceptionTranslationFilter}，安全模块配置的
     * {@code AccessDeniedHandler/AuthenticationEntryPoint} 对这条路径就成了死代码。
     *
     * <p>识别放在兜底方法里按类名进行，而不是为安全异常单独声明 {@code @ExceptionHandler}：
     * 这样本类不必引用 Spring Security 的类型，advice 的数量和顺序也不变，应用自己的异常处理器
     * 仍然优先。只看异常本身、不沿 cause 链识别，被其他异常包住的安全异常仍按普通运行时异常处理。
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        if (isSecurityException(e)) {
            throw e;
        }
        log.error("Runtime exception occurred at {}: {}", request.getRequestURI(), e.getMessage(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(500, Messages.get("web.error.runtime")));
    }
    
    /**
     * 处理HTTP媒体类型不可接受异常
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiResponse<Void>> handleMediaTypeNotAcceptableException(HttpMediaTypeNotAcceptableException e, HttpServletRequest request) {
        log.warn("Media type not acceptable exception occurred at {}: {}", request.getRequestURI(), e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE)
                .body(ApiResponse.failure(406, Messages.get("web.error.media-type", e.getMessage())));
    }
    
    /**
     * 处理其他未捕获的异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception e, HttpServletRequest request) {
        log.error("Unexpected exception occurred at {}: {}", request.getRequestURI(), e.getMessage(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(500, Messages.get("web.error.internal")));
    }

    /**
     * 原样重抛传入的异常。
     *
     * @deprecated 不再作为 {@code @ExceptionHandler} 注册：安全异常由
     * {@link #handleRuntimeException} 按类名识别后直接抛出，不再经过本方法，所以子类对本方法的覆盖
     * 不会生效。保留本方法是为了 Java API 与行为兼容，框架不再调用它。
     * @param e 要原样抛出的异常
     * @throws Exception 始终是传入的异常本身
     */
    @Deprecated
    public void rethrowSecurityExceptions(Exception e) throws Exception {
        throw e;
    }

    /**
     * 异常本身是否是 Spring Security 的安全异常（按类名沿继承链判断，不看 cause 链）。
     */
    private static boolean isSecurityException(Throwable e) {
        for (Class<?> type = e.getClass(); type != null && Throwable.class.isAssignableFrom(type);
                type = type.getSuperclass()) {
            if (SECURITY_EXCEPTION_TYPES.contains(type.getName())) {
                return true;
            }
        }
        return false;
    }
}