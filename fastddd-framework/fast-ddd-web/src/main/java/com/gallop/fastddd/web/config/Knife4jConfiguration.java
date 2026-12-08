package com.gallop.fastddd.web.config;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * knife4j 页面的配置：注册 {@code /doc.html}、页面静态文件和 {@code /webjars/**} 的静态资源映射，并把
 * {@link Knife4jProperties} 暴露成 {@link Knife4jEnhanceConfiguration} 供应用读取。
 *
 * <p>增强功能（界面设置、生产屏蔽、Basic 认证）由 knife4j 的自动配置提供，开关是 {@code knife4j.enable}。
 * 框架在启动时把 {@code fastddd.web.knife4j.*} 折算过去（规则见 {@link Knife4jProperties}），这里不用再做什么。
 *
 * <p>这个配置类在 {@code com.gallop.fastddd.web} 包下，由框架的组件扫描注册，条件只看类路径上有没有 knife4j
 * 和 {@code fastddd.web.knife4j.enabled}，不依赖和其他自动配置的先后顺序。
 *
 * @author gallop
 * @since 2025-01-15
 */
@Configuration
@EnableKnife4j
@ConditionalOnClass(name = "com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j")
@ConditionalOnProperty(name = "fastddd.web.knife4j.enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(Knife4jProperties.class)
public class Knife4jConfiguration implements WebMvcConfigurer {

    /**
     * 页面的静态文件默认让浏览器缓存多久。这些文件名带内容哈希（{@code app.c31badf5.js}），内容变了文件名就变，
     * 缓存多久都不会读到旧文件；7 天和常用的静态资源缓存策略一致。
     */
    static final Duration WEB_JARS_MAX_AGE = Duration.ofDays(7);

    /**
     * knife4j 4.5.0 页面自己的静态文件在 {@code /webjars/} 下的目录（脚本、样式、字体、图片）。只给它们加缓存时间：
     * 文件名带内容哈希。{@code /webjars/**} 下别的文件（别的 webjar 的、应用自己的，knife4j 自己的 OAuth2 授权页）
     * 不一定带，升级后地址不变、内容会变，加了缓存时间浏览器会拿着旧文件。
     */
    private static final List<String> KNIFE4J_STATIC_FILE_DIRECTORIES = List.of("js", "css", "fonts", "img");

    private final Knife4jProperties properties;

    /** Spring Boot 的 Web 配置，{@code spring.web.resources.cache.cachecontrol} 从这里读；不是 Web 应用时没有这个 Bean。 */
    private final WebProperties webProperties;

    public Knife4jConfiguration(Knife4jProperties properties, ObjectProvider<WebProperties> webProperties) {
        this.properties = properties;
        this.webProperties = webProperties.getIfAvailable();
    }

    /**
     * 配置静态资源处理：knife4j 页面（{@code /doc.html}）、它的静态文件（{@link #KNIFE4J_STATIC_FILE_DIRECTORIES}）
     * 和 {@code /webjars/**}。
     *
     * <p>缓存时间分两样。页面本身每次都向服务器确认（{@code no-cache}）：它和静态文件必须来自同一个版本，后端升级后
     * 浏览器里留着的旧页面会去要已经不存在的文件名。静态文件让浏览器缓存，时间见 {@link #webJarsCacheControl}：
     * 页面第一次点开某个接口时才去加载十几个文件，一共 2 MB 多，以前不带缓存时间，每次打开页面都重新下载；
     * 后端重启期间点接口，这些请求失败，knife4j 4.5.0 不重试，右侧的页签就是一片空白，要刷新才恢复。
     *
     * <p>静态文件一个目录一个映射：资源映射拿地址里匹配到的那一段去找文件，{@code /webjars/js/**} 匹配到的只剩
     * 文件名，所以位置要指到 {@code webjars/js/}。这四个目录下的文件走更具体的那几个映射（Spring MVC 按地址匹配，
     * 更具体的优先，和注册的先后无关），带上缓存时间。
     *
     * <p>{@code /webjars/**} 本身的映射照旧注册（1.1.3 起就有），不带缓存时间：接住 {@code /webjars/} 下其余的地址，
     * 其中有 knife4j 自己的 OAuth2 授权页（{@code webjars/oauth/}，文件名不带哈希）。应用关掉 Spring Boot 的静态资源
     * 映射（{@code spring.web.resources.add-mappings=false}）时，没有它这些文件就取不到了。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (properties.isEnabled()) {
            registry.addResourceHandler("/doc.html**")
                    .addResourceLocations("classpath:/META-INF/resources/")
                    .setCacheControl(CacheControl.noCache());
            for (String directory : KNIFE4J_STATIC_FILE_DIRECTORIES) {
                registry.addResourceHandler("/webjars/" + directory + "/**")
                        .addResourceLocations("classpath:/META-INF/resources/webjars/" + directory + "/")
                        .setCacheControl(webJarsCacheControl(webProperties));
            }
            registry.addResourceHandler("/webjars/**")
                    .addResourceLocations("classpath:/META-INF/resources/webjars/");
        }
    }

    /**
     * knife4j 静态文件的缓存时间，取值顺序和 Spring Boot 给自己注册的静态资源映射一样：先看
     * {@code spring.web.resources.cache.cachecontrol}，再看 {@code spring.web.resources.cache.period}（换算见
     * {@link #asSpringMvcWritesIt}），都没配置时用 {@link #WEB_JARS_MAX_AGE}。使用者配置了静态资源的缓存时间，却只对
     * Spring Boot 自己的静态资源生效、knife4j 的还是 7 天，不对。
     */
    static CacheControl webJarsCacheControl(WebProperties webProperties) {
        if (webProperties != null) {
            WebProperties.Resources.Cache cache = webProperties.getResources().getCache();
            CacheControl configured = cache.getCachecontrol().toHttpCacheControl();
            if (configured != null) {
                return configured;
            }
            Duration period = cache.getPeriod();
            if (period != null) {
                return asSpringMvcWritesIt(period.getSeconds());
            }
        }
        return CacheControl.maxAge(WEB_JARS_MAX_AGE).cachePublic();
    }

    /**
     * {@code spring.web.resources.cache.period} 换成缓存时间，和 Spring Boot 注册自己的静态资源映射、Spring MVC 写响应头
     * 时一样：按整秒算，0 是「不要缓存」，负数不写缓存时间。
     */
    private static CacheControl asSpringMvcWritesIt(long seconds) {
        if (seconds == 0) {
            return CacheControl.noStore();
        }
        if (seconds < 0) {
            return CacheControl.empty();
        }
        return CacheControl.maxAge(seconds, TimeUnit.SECONDS);
    }

    /**
     * Knife4j增强配置Bean
     */
    @Bean
    public Knife4jEnhanceConfiguration knife4jEnhanceConfiguration() {
        return new Knife4jEnhanceConfiguration(properties);
    }

    /**
     * Knife4j增强配置内部类
     */
    public static class Knife4jEnhanceConfiguration {
        private final Knife4jProperties properties;

        public Knife4jEnhanceConfiguration(Knife4jProperties properties) {
            this.properties = properties;
        }

        /**
         * 获取基础配置
         */
        public Knife4jProperties getProperties() {
            return properties;
        }

        /**
         * 是否启用增强功能
         */
        public boolean isEnhanceEnabled() {
            return properties.isEnhance();
        }

        /**
         * 是否启用生产环境屏蔽
         */
        public boolean isProductionEnabled() {
            return properties.isProduction();
        }

        /**
         * 获取基础认证配置
         */
        public Knife4jProperties.Basic getBasicAuth() {
            return properties.getBasic();
        }
    }
}