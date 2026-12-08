package com.gallop.fastddd.consumer.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 安全模块 + knife4j 页面的静态文件。Spring Security 默认给每个响应写 {@code Cache-Control: no-store}，所以开着
 * 安全模块时每次打开页面都重新下载脚本。现在 knife4j 页面的静态文件带着自己的缓存时间，Spring Security 不覆盖它；
 * 其余响应照旧是 Spring Security 的默认值。
 *
 * <p>knife4j 页面的脚本和样式在 {@code /webjars/**} 下，要先过安全模块的白名单。这里不依赖默认白名单的内容，
 * 自己写了一份带着 {@code /webjars/**} 的（写了自己的，默认的那份就不算了），也就是一个用 knife4j 页面、又自己写了
 * 白名单的应用要做的事。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = IdentityDisabledConsumerTest.App.class, properties = {
        "fastddd.security.http.permit-all-paths[0]=/public/**",
        "fastddd.security.http.permit-all-paths[1]=/auth/**",
        "fastddd.security.http.permit-all-paths[2]=/api/auth/login",
        "fastddd.security.http.permit-all-paths[3]=/api/auth/code/send",
        "fastddd.security.http.permit-all-paths[4]=/api/auth/refresh",
        "fastddd.security.http.permit-all-paths[5]=/actuator/health",
        "fastddd.security.http.permit-all-paths[6]=/actuator/health/**",
        "fastddd.security.http.permit-all-paths[7]=/actuator/info",
        "fastddd.security.http.permit-all-paths[8]=/swagger-ui/**",
        "fastddd.security.http.permit-all-paths[9]=/v3/api-docs/**",
        "fastddd.security.http.permit-all-paths[10]=/swagger-resources/**",
        "fastddd.security.http.permit-all-paths[11]=/doc.html",
        "fastddd.security.http.permit-all-paths[12]=/error",
        "fastddd.security.http.permit-all-paths[13]=/webjars/**"})
@AutoConfigureMockMvc
class WebJarsCachingWithSecurityConsumerTest {

    /** Spring Security 的 CacheControlHeadersWriter 默认写的值（本机 spring-security-web 6.5.11 上量的）。 */
    private static final String SECURITY_DEFAULT = "no-cache, no-store, max-age=0, must-revalidate";

    private static final Pattern SCRIPT_ADDRESS = Pattern.compile("src\\s*=\\s*\"?/?(webjars/js/[^\"\\s>]+)");

    @Autowired
    private MockMvc mockMvc;

    /** 页面里写的第一个脚本文件的地址（相对地址 {@code webjars/js/…}，不带引号）。文件名带内容哈希，不写死。 */
    private static String firstScriptOfThePage(MockMvc mockMvc) throws Exception {
        String page = mockMvc.perform(get("/doc.html")).andReturn().getResponse().getContentAsString();
        Matcher script = SCRIPT_ADDRESS.matcher(page);
        assertThat(script.find()).as("/doc.html 里要有脚本文件的地址").isTrue();
        return "/" + script.group(1);
    }

    @Test
    void thePagesStaticFilesShouldKeepTheirCachingTimeWithSecurityOn() throws Exception {
        mockMvc.perform(get(firstScriptOfThePage(mockMvc)))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=604800, public"));
    }

    @Test
    void thePageItselfShouldBeCheckedWithTheServer() throws Exception {
        MvcResult page = mockMvc.perform(get("/doc.html")).andExpect(status().isOk()).andReturn();

        assertThat(page.getResponse().getHeader("Cache-Control")).isEqualTo("no-cache");
        assertThat(page.getResponse().getHeader("Pragma")).as("Spring Security 不再补自己的那几个头").isNull();
        assertThat(page.getResponse().getHeader("Expires")).isNull();
    }

    @Test
    void otherResponsesShouldKeepSpringSecuritysDefault() throws Exception {
        mockMvc.perform(get("/api/probe/secured"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", SECURITY_DEFAULT));
    }
}
