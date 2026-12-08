package com.gallop.fastddd.web.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.List;

/**
 * Web MVC配置类
 * 配置消息转换器和其他Web相关设置
 * 
 * @author FastDDD Framework Team
 * @version 1.0.0-SNAPSHOT
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    
    @Autowired
    private ObjectMapper objectMapper;
    
    /**
     * 扩展消息转换器
     * 确保MappingJackson2HttpMessageConverter正确配置并支持application/json
     */
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        // 创建Jackson消息转换器
        MappingJackson2HttpMessageConverter jackson2HttpMessageConverter = new MappingJackson2HttpMessageConverter();
        jackson2HttpMessageConverter.setObjectMapper(objectMapper);
        
        // 设置支持的媒体类型
        // 注意：不包含 TEXT_PLAIN — Spring MVC 的 SSE 支持（Flux<ServerSentEvent> / SseEmitter）
        // 内部以 TEXT_PLAIN 发送 SSE 帧文本，如果 Jackson converter 拦截了 TEXT_PLAIN，
        // 会将整个 SSE 帧 JSON 序列化（加引号、转义换行符），导致前端无法解析。
        List<MediaType> mediaTypes = new ArrayList<>();
        mediaTypes.add(MediaType.APPLICATION_JSON);
        mediaTypes.add(MediaType.APPLICATION_JSON_UTF8);
        jackson2HttpMessageConverter.setSupportedMediaTypes(mediaTypes);
        
        // 添加到转换器列表的开头，确保优先使用
        converters.add(0, jackson2HttpMessageConverter);

        // byte[] 的转换器必须排在 Jackson 前面。消息转换器列表读写共用，所以返回值和 @RequestBody 都受影响。
        // Jackson 转换器只认 application/json，但在这个媒体类型下对任何返回类型都声明“可写”。
        // 它一旦排在前面，返回 byte[] 的接口会被序列化成一串 base64 字符串，@RequestBody byte[]
        // 也会被当成 JSON 解码。springdoc 的 /v3/api-docs 返回的正是 byte[]，knife4j 因此读不到文档。
        moveByteArrayConverterFirst(converters);
    }

    /**
     * 把列表里已有的 ByteArrayHttpMessageConverter 挪回最前面（没有就不动）。
     */
    private static void moveByteArrayConverterFirst(List<HttpMessageConverter<?>> converters) {
        for (int i = 1; i < converters.size(); i++) {
            if (converters.get(i) instanceof ByteArrayHttpMessageConverter) {
                converters.add(0, converters.remove(i));
                return;
            }
        }
    }
}