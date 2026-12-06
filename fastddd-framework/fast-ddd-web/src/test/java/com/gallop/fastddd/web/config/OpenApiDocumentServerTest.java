package com.gallop.fastddd.web.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 接口文档里的服务器地址（{@code servers}）：只有配置了 {@code fastddd.web.openapi.server.url} 才写进文档。
 *
 * <p>以前不配置也写 {@code http://localhost:8080}。应用不在 8080 端口上时，swagger-ui 的 Try it out 就把请求
 * 发到这个地址上去（Failed to fetch），knife4j 首页显示的 host 也是它。现在不写：springdoc 按请求自己的地址生成
 * 一个，swagger-ui 用当前这个地址发请求（{@link OpenApiServerAddressTest}）。
 *
 * @author gallop
 * @since 2026-12-07
 */
class OpenApiDocumentServerTest {

    private static OpenAPI document(OpenApiProperties properties) {
        return new OpenApiConfiguration(properties).defaultOpenAPI();
    }

    @Test
    void withoutAConfiguredServerTheDocumentShouldNotNameOne() {
        assertThat(document(new OpenApiProperties()).getServers()).isNullOrEmpty();
    }

    @Test
    void aConfiguredServerShouldBeNamedWithItsDescription() {
        OpenApiProperties properties = new OpenApiProperties();
        properties.getServer().setUrl("https://api.example.com");
        properties.getServer().setDescription("测试环境");

        assertThat(document(properties).getServers())
                .extracting(Server::getUrl, Server::getDescription)
                .containsExactly(tuple("https://api.example.com", "测试环境"));
    }

    @Test
    void aConfiguredServerWithoutADescriptionShouldCarryOnlyItsAddress() {
        OpenApiProperties properties = new OpenApiProperties();
        properties.getServer().setUrl("https://api.example.com");

        assertThat(document(properties).getServers())
                .extracting(Server::getUrl, Server::getDescription)
                .containsExactly(tuple("https://api.example.com", null));
    }

    @Test
    void aBlankServerAddressShouldCountAsNotConfigured() {
        OpenApiProperties properties = new OpenApiProperties();
        properties.getServer().setUrl("   ");
        properties.getServer().setDescription("测试环境");

        assertThat(document(properties).getServers()).isNullOrEmpty();
    }
}
