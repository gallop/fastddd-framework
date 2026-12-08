package com.gallop.fastddd.web.config;

import com.gallop.fastddd.web.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * knife4j 页面自己的静态文件让浏览器缓存 7 天：脚本、样式文件，以及样式文件引用的字体和图片。页面本身
 * （{@code /doc.html}）每次都向服务器确认。
 *
 * <p>页面第一次点开某个接口时才去加载十几个脚本和样式文件，一共 2 MB 多。以前这些文件不带缓存时间，每次打开
 * 页面都重新下载；后端重启期间点接口，这些请求失败，knife4j 4.5.0 不重试，右侧的页签就是一片空白，要刷新才恢复。
 * 文件名带着内容哈希，缓存放心。
 *
 * <p>页面本身不能缓存：它和这些文件必须来自同一个版本，后端升级后缓存的旧页面会去要已经不存在的文件名。
 *
 * @author gallop
 * @since 2026-12-07
 */
@SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebJarsCachingTest {

    private static final Pattern STYLESHEET_ADDRESS = Pattern.compile("href\\s*=\\s*\"?/?(webjars/css/[^\"\\s>]+)");
    private static final Pattern STYLESHEET_REFERENCE = Pattern.compile("url\\(\\s*['\"]?([^'\")]+)['\"]?\\s*\\)");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }

    /**
     * 页面里写的脚本和样式文件的地址（相对地址 {@code webjars/js/…}，不带引号）。文件名带内容哈希，不写死。
     * 脚本包括第一次点开某个接口时才加载的那些（{@code chunk-….js}），出问题时空白的正是它们。
     */
    private List<String> filesOfThePage() {
        String page = get("/doc.html").getBody();
        List<String> files = new ArrayList<>(Knife4jPageFiles.scriptsOf(page));
        collect(STYLESHEET_ADDRESS, page, files);
        assertThat(files).as("/doc.html 里引用的脚本和样式文件").hasSizeGreaterThan(5);
        assertThat(files).as("第一次点开接口时才加载的脚本").anyMatch(file -> file.contains("/chunk-") && file.endsWith(".js"));
        return files;
    }

    private static void collect(Pattern pattern, String text, List<String> files) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            files.add("/" + matcher.group(1));
        }
    }

    /** 样式文件里引用的字体和图片的地址（{@code ../../webjars/fonts/…} 是相对样式文件写的），去掉 {@code #…}。 */
    private Set<String> filesTheStylesheetsUse() {
        Set<String> files = new LinkedHashSet<>();
        for (String stylesheet : filesOfThePage().stream().filter(file -> file.contains("/css/")).toList()) {
            Matcher reference = STYLESHEET_REFERENCE.matcher(get(stylesheet).getBody());
            while (reference.find()) {
                String address = reference.group(1).split("#", 2)[0];
                if (address.contains("../../webjars/")) {
                    files.add("/" + address.substring(address.indexOf("webjars/")));
                }
            }
        }
        assertThat(files).as("样式文件里引用的字体和图片").hasSizeGreaterThan(5);
        return files;
    }

    @Test
    void thePagesScriptsAndStylesheetsShouldBeCachedByTheBrowserForSevenDays() {
        for (String file : filesOfThePage()) {
            ResponseEntity<String> response = get(file);

            assertThat(response.getStatusCode().value()).as(file).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(file).isEqualTo("max-age=604800, public");
        }
    }

    @Test
    void theFontsAndImagesTheStylesheetsUseShouldBeCachedToo() {
        for (String file : filesTheStylesheetsUse()) {
            ResponseEntity<String> response = get(file);

            assertThat(response.getStatusCode().value()).as(file).isEqualTo(200);
            assertThat(response.getHeaders().getCacheControl()).as(file).isEqualTo("max-age=604800, public");
        }
    }

    @Test
    void thePageItselfShouldAlwaysBeCheckedWithTheServer() {
        assertThat(get("/doc.html").getHeaders().getCacheControl()).isEqualTo("no-cache");
    }
}
