package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Knife4jProperties} 什么都不配置时的取值：增强是关的，界面设置是 knife4j 页面的默认值。
 * 这里的值要和实际行为一致——使用者注入这个对象读到的，就是页面实际在用的。
 *
 * @author gallop
 * @since 2026-12-06
 */
class Knife4jPropertiesTest {

    private static Knife4jProperties bind(MockEnvironment environment) {
        return Binder.get(environment)
                .bindOrCreate("fastddd.web.knife4j", Bindable.of(Knife4jProperties.class));
    }

    @Test
    void nothingConfiguredShouldMeanNoEnhancement() {
        Knife4jProperties properties = bind(new MockEnvironment());

        assertThat(properties.isEnabled()).as("knife4j 页面的开关").isTrue();
        assertThat(properties.isEnhance()).isFalse();
        assertThat(properties.isProduction()).isFalse();
        assertThat(properties.getBasic().isEnable()).isFalse();
        assertThat(properties.getBasic().getUsername()).isEmpty();
        assertThat(properties.getBasic().getPassword()).isEmpty();
    }

    @Test
    void nothingConfiguredShouldMeanTheKnife4jPageDefaultsForTheSettings() {
        Knife4jProperties.Setting setting = bind(new MockEnvironment()).getSetting();

        assertThat(setting.isEnable()).isTrue();
        assertThat(setting.getLanguage()).isEqualTo("zh-CN");
        assertThat(setting.isEnableSearch()).isTrue();
        assertThat(setting.isEnableFooter()).isTrue();
        assertThat(setting.isEnableFooterCustom()).isFalse();
        assertThat(setting.getFooterCustomContent()).isEmpty();
        assertThat(setting.isEnableDynamicParameter()).isFalse();
        assertThat(setting.isEnableDebug()).isTrue();
        assertThat(setting.isEnableOpenApi()).isTrue();
        assertThat(setting.isEnableGroup()).isTrue();
    }

    @Test
    void configuredValuesShouldBeBound() {
        Knife4jProperties properties = bind(new MockEnvironment()
                .withProperty("fastddd.web.knife4j.enhance", "true")
                .withProperty("fastddd.web.knife4j.production", "true")
                .withProperty("fastddd.web.knife4j.basic.enable", "true")
                .withProperty("fastddd.web.knife4j.basic.username", "doc-user")
                .withProperty("fastddd.web.knife4j.basic.password", "doc-password")
                .withProperty("fastddd.web.knife4j.setting.enable-search", "false")
                .withProperty("fastddd.web.knife4j.setting.footer-custom-content", "ours"));

        assertThat(properties.isEnhance()).isTrue();
        assertThat(properties.isProduction()).isTrue();
        assertThat(properties.getBasic().isEnable()).isTrue();
        assertThat(properties.getBasic().getUsername()).isEqualTo("doc-user");
        assertThat(properties.getBasic().getPassword()).isEqualTo("doc-password");
        assertThat(properties.getSetting().isEnableSearch()).isFalse();
        assertThat(properties.getSetting().getFooterCustomContent()).isEqualTo("ours");
    }
}
