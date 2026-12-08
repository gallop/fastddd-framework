package com.gallop.fastddd.web.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.autoconfigure.web.WebProperties.Resources.Cache.Cachecontrol;
import org.springframework.boot.convert.DurationStyle;

import java.time.Duration;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * knife4j 页面静态文件的缓存时间：使用者配置了 {@code spring.web.resources.cache.cachecontrol} 或者
 * {@code spring.web.resources.cache.period} 就用它（前者优先），没配置时框架给 7 天。
 *
 * @author gallop
 * @since 2026-12-07
 */
class WebJarsCacheControlTest {

    private static WebProperties withCacheControl(Consumer<Cachecontrol> configuration) {
        WebProperties properties = new WebProperties();
        configuration.accept(properties.getResources().getCache().getCachecontrol());
        return properties;
    }

    private static String headerValue(WebProperties webProperties) {
        return Knife4jConfiguration.webJarsCacheControl(webProperties).getHeaderValue();
    }

    @Test
    void nothingConfiguredShouldGiveSevenDaysToThePublic() {
        assertThat(headerValue(new WebProperties())).isEqualTo("max-age=604800, public");
    }

    @Test
    void withoutSpringBootsWebConfigurationShouldGiveSevenDaysToo() {
        // 不是 Web 应用时没有 WebProperties 这个 Bean
        assertThat(headerValue(null)).isEqualTo("max-age=604800, public");
    }

    @Test
    void theConfiguredCachingTimeShouldBeUsed() {
        assertThat(headerValue(withCacheControl(control -> control.setMaxAge(Duration.ofHours(1)))))
                .isEqualTo("max-age=3600");
    }

    @Test
    void aConfiguredProhibitionToStoreShouldBeUsedToo() {
        assertThat(headerValue(withCacheControl(control -> control.setNoStore(true)))).isEqualTo("no-store");
    }

    /** 照 Spring Boot 绑定 {@code spring.web.resources.cache.period} 的写法给一个时间（{@code 30d}、{@code 500ms}）。 */
    private static WebProperties withCachingPeriod(String period) {
        WebProperties properties = new WebProperties();
        properties.getResources().getCache().setPeriod(DurationStyle.detectAndParse(period));
        return properties;
    }

    /** Spring Boot 给自己的静态资源配了 {@code spring.web.resources.cache.period}：knife4j 的静态文件也按它来，不另外换成 7 天。 */
    @Test
    void theCachingPeriodSpringBootGivesItsOwnStaticResourcesShouldBeUsed() {
        assertThat(headerValue(withCachingPeriod("30d"))).isEqualTo("max-age=2592000");
    }

    /**
     * 换算和 Spring Boot 注册自己的静态资源映射时一样：交给 Spring MVC 的是整秒，0 是「不要缓存」，负数不写缓存时间
     * （最后一行等号后面是空的：没有 Cache-Control）。
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(value = {"0s|no-store", "500ms|no-store", "1500ms|max-age=1", "-1d|"}, delimiter = '|')
    void aCachingPeriodIsConvertedTheWaySpringBootConvertsIt(String period, String expected) {
        assertThat(headerValue(withCachingPeriod(period))).isEqualTo(expected);
    }

    /** 两个都配了时 {@code cachecontrol} 优先，和 Spring Boot 一样。 */
    @Test
    void theConfiguredCacheControlShouldWinOverTheCachingPeriod() {
        WebProperties properties = withCachingPeriod("30d");
        properties.getResources().getCache().getCachecontrol().setMaxAge(Duration.ofHours(1));

        assertThat(headerValue(properties)).isEqualTo("max-age=3600");
    }
}
