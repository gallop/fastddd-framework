package com.gallop.fastddd.web.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 让接口文档的开关关得干净：关掉的那些入口一律返回 404，响应体是空的。
 *
 * <p>以前开关只管住各自那一半。{@code fastddd.web.openapi.enabled=false} 只是让框架自己的 OpenAPI 配置不注册，
 * springdoc 的文档地址和 knife4j 的页面照样能打开；{@code springdoc.api-docs.enabled=false} 时文档地址没人处理，
 * 落到静态资源的映射上，被全局异常处理兜成 500；{@code fastddd.web.knife4j.enabled=false} 只是不注册框架的
 * knife4j 配置，{@code /doc.html} 仍由 Spring Boot 的默认静态资源映射从 knife4j 的 jar 里读出来。
 *
 * <p>这里按 {@link ApiDocsSwitches} 算出来的结果拦截：
 * <ul>
 *   <li>接口文档关着：{@code springdoc.api-docs.path} 本身和它下面的所有地址（各个分组、yaml、swagger-config）。
 *       knife4j 页面和 swagger-ui 离开接口文档没法用，一起关。</li>
 *   <li>swagger-ui 关着：{@code springdoc.swagger-ui.path} 和它的静态资源目录。</li>
 *   <li>knife4j 页面关着：{@code /doc.html}。请求 {@code /doc.html} 读到的是应用自己的页面时不动它。</li>
 * </ul>
 * 其余地址不在拦截范围里：swagger-ui 的 webjar、knife4j 的 js 和 css，以及接口文档开着时 springdoc 的控制器
 * 自己接走的地址（例如两个页面都关着时的 {@code /v3/api-docs/swagger-config}，springdoc 把它当成不存在的分组）。
 *
 * <p>拦截放在一个排在最后的处理器映射里（见 {@link ClosedApiDocsEntriesHandlerMapping}）：应用自己的控制器、
 * 函数式路由、视图控制器照常优先，这里接住的只是那些本来会落到静态资源映射上的请求。应用不想让这里拦某个地址时，
 * 给它声明一个控制器或者路由函数；应用自己注册的 {@code HandlerMapping}（例如 {@code SimpleUrlHandlerMapping}）
 * 要设更靠前的 order，不设的话它默认排在最后，落在这个映射后面。
 *
 * <p>开关里的警告（配置有问题但不致命的地方）在创建这个 Bean 时输出，所以它们在启动日志里出现一次。开关装进环境
 * 之后才加进来的配置源（{@code @PropertySource}、Spring Cloud 的 bootstrap）里也有矛盾时，解析在这里才看得到：
 * 应用已经启动，不能再让它失败，矛盾同样写进启动日志。
 *
 * <p>这个配置类在 {@code com.gallop.fastddd.web} 包下，由框架的组件扫描注册，条件只看是不是 Servlet Web 应用。
 * 它不用 springdoc 和 knife4j 的类，所以这两个依赖有没有都不影响。
 *
 * @author gallop
 * @since 2026-12-06
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ApiDocsSwitchConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ApiDocsSwitchConfiguration.class);

    private static final String KNIFE4J_PAGE = "/doc.html";

    /** 框架注册 knife4j 页面时用的资源位置；Spring Boot 的默认静态资源目录里也有它。 */
    private static final String META_INF_RESOURCES = "classpath:/META-INF/resources/";

    /** knife4j 的页面所在的 jar 的名字。 */
    private static final String KNIFE4J_UI_JAR = "knife4j-openapi3-ui";

    /**
     * 把关掉的入口变成 404 的处理器映射（应用自己的处理器照常优先，见类注释）。
     */
    @Bean
    public HandlerMapping closedApiDocsEntries(Environment environment, WebProperties webProperties,
                                               ResourceLoader resourceLoader) {
        ApiDocsSwitches switches = ApiDocsSwitches.resolve(environment, resourceLoader.getClassLoader());
        switches.warnings().forEach(warning -> log.warn("接口文档配置需要留意：{}", warning));
        // 开关装进环境之后才加进来的配置源（@PropertySource、Spring Cloud 的 bootstrap）里也有矛盾时，解析在这里才看得到。
        // 应用已经启动，不能再让它失败，矛盾写进启动日志。
        switches.problems().forEach(problem -> log.warn("接口文档配置有矛盾（启动之后才加进来的配置里）：{}", problem));

        String apiDocsPath = switches.apiDocsPath();
        // 接口文档地址写成 / 时，它下面的所有地址就是整个应用，不能拦
        boolean documentsAddressIsTheRoot = apiDocsPath.replace("/", "").isEmpty();

        List<String> closedEntries = new ArrayList<>();
        if (!switches.documentsEnabled() && !documentsAddressIsTheRoot) {
            closedEntries.add(apiDocsPath);
            closedEntries.add(apiDocsPath + ".yaml");
        }
        if (!switches.swaggerUiEnabled()) {
            closedEntries.add(switches.swaggerUiPath());
            closedEntries.add(swaggerUiRoot(switches.swaggerUiPath()));
        }
        if ((!switches.knife4jPageEnabled() || !switches.documentsEnabled())
                && docHtmlComesFromKnife4j(switches.knife4jPageEnabled(), webProperties, resourceLoader)) {
            closedEntries.add(KNIFE4J_PAGE);
        }
        return new ClosedApiDocsEntriesHandlerMapping(closedEntries);
    }

    /** springdoc 把 swagger-ui 的静态资源放在入口地址所在目录的 swagger-ui 下（{@code /docs/ui.html} → {@code /docs/swagger-ui}）。 */
    private static String swaggerUiRoot(String swaggerUiPath) {
        return swaggerUiPath.substring(0, swaggerUiPath.lastIndexOf('/')) + "/swagger-ui";
    }

    /**
     * 请求 {@code /doc.html} 会不会读到 knife4j 的页面。
     *
     * <p>页面开关开着时，接 {@code /doc.html} 的是框架给 knife4j 页面注册的资源映射（{@link Knife4jConfiguration}），
     * 它固定指向 {@code classpath:/META-INF/resources/}，应用怎么改静态资源目录都不影响：那里的 {@code doc.html}
     * 是 knife4j 的就是。类路径上没有 knife4j 时那里没有它的页面，结果一样是 false。
     *
     * <p>页面开关关着时这个映射不注册，由 Spring Boot 的静态资源映射提供：按静态资源目录的顺序找第一个
     * {@code doc.html}，Spring Boot 提供的就是它，在 knife4j 的 jar 里才是。静态资源目录里没有时再看
     * {@code META-INF/resources}（没人提供它，关掉只是为了不让它落到别处被兜成 500）。读到的是应用自己的页面，
     * 或者根本没有这个文件时，返回 false。
     */
    private static boolean docHtmlComesFromKnife4j(boolean pageEnabled, WebProperties webProperties,
                                                   ResourceLoader resourceLoader) {
        if (pageEnabled) {
            return isKnife4jsPage(resourceLoader.getResource(META_INF_RESOURCES + KNIFE4J_PAGE.substring(1)));
        }
        String[] staticLocations = webProperties.getResources().getStaticLocations();
        String[] candidates = new String[staticLocations.length + 1];
        System.arraycopy(staticLocations, 0, candidates, 0, staticLocations.length);
        candidates[staticLocations.length] = META_INF_RESOURCES;
        for (String location : candidates) {
            Resource docHtml = resourceLoader.getResource(
                    (location.endsWith("/") ? location : location + "/") + KNIFE4J_PAGE.substring(1));
            if (isKnife4jsPage(docHtml)) {
                return true;
            }
            if (docHtml.exists()) {
                // 第一个 doc.html 就是 Spring Boot 会提供的那个，后面还有别的也不看
                return false;
            }
        }
        return false;
    }

    /**
     * 这个 {@code doc.html} 是不是 knife4j 页面自己的。knife4j 的页面在它的界面 jar 里（knife4j-openapi3-ui）；
     * 应用自己的页面在应用的目录或者 jar 里。读不出它在哪里时当作不是：宁可漏拦，也不拦掉应用自己的页面。
     */
    private static boolean isKnife4jsPage(Resource docHtml) {
        try {
            return docHtml.exists() && docHtml.getURL().toString().contains(KNIFE4J_UI_JAR);
        } catch (IOException ignored) {
            return false;
        }
    }
}
