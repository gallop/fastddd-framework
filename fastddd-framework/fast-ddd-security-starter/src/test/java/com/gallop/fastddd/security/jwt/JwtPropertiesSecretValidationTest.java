package com.gallop.fastddd.security.jwt;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link JwtProperties#validateHmacSecret()} 对「没解析的占位符」的识别。
 *
 * <p>配置写的是 {@code secret: ${JWT_SECRET}}。环境变量没设置时 Spring Boot 不报错，
 * 而是把占位符原样绑定进来；它长度不够，以前报的是「至少 64 字节」，让人以为密钥太短。
 *
 * @author gallop
 * @since 2026-12-05
 */
class JwtPropertiesSecretValidationTest {

    @Test
    void unresolvedPlaceholderShouldNameTheMissingVariable() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("${JWT_SECRET}");

        assertThatThrownBy(properties::validateHmacSecret)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET")
                .hasMessageContaining("not set");
    }

    @Test
    void unresolvedPlaceholderShouldBeReportedForAnyVariableName() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("${MY_APP_JWT_KEY}");

        assertThatThrownBy(properties::validateHmacSecret)
                .hasMessageContaining("MY_APP_JWT_KEY");
    }

    @Test
    void longUnresolvedPlaceholderShouldBeRejected() {
        // 变量名本身很长时，占位符超过 64 字节；只做长度检查会把它当成密钥用下去
        JwtProperties properties = new JwtProperties();
        properties.setSecret("${" + "A".repeat(70) + "}");

        assertThatThrownBy(properties::validateHmacSecret)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not set");
    }

    @Test
    void unresolvedPlaceholderShouldBeReportedBeforeExampleValueCheck() {
        // 变量名里带着示例值的字样时，报的仍然是「变量没有设置」，而不是「看起来是示例值」
        JwtProperties properties = new JwtProperties();
        properties.setSecret("${" + "EXAMPLE".repeat(12) + "}");

        assertThatThrownBy(properties::validateHmacSecret)
                .hasMessageContaining("not set")
                .hasMessageNotContaining("looks like an example");
    }

    @Test
    void dollarSignWithoutBracesShouldNotBeTreatedAsPlaceholder() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("test-secret-key-for-jwt-token-generation-must-be-long-enough"
                + "-for-hs512-algorithm$");

        assertThatCode(properties::validateHmacSecret).doesNotThrowAnyException();
    }
}
