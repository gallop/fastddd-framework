package com.gallop.fastddd.web.config;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 测试辅助：从 knife4j 页面（{@code doc.html}）里读出它引用的脚本文件的地址。页面打开就加载的两个用
 * {@code <script src=webjars/js/…>} 写，第一次点开某个接口时才用到的那些用
 * {@code <link href=webjars/js/chunk-….js rel=prefetch>} 写，地址都不带引号。
 *
 * @author gallop
 * @since 2026-12-07
 */
final class Knife4jPageFiles {

    private static final Pattern SCRIPT_ADDRESS = Pattern.compile("(?:src|href)\\s*=\\s*\"?/?(webjars/js/[^\"\\s>]+)");

    private Knife4jPageFiles() {
    }

    /** 页面里引用的脚本文件的地址（{@code /webjars/js/…}），按出现的先后。文件名带内容哈希，不写死。 */
    static List<String> scriptsOf(String page) {
        List<String> scripts = new ArrayList<>();
        Matcher matcher = SCRIPT_ADDRESS.matcher(page);
        while (matcher.find()) {
            scripts.add("/" + matcher.group(1));
        }
        return scripts;
    }

    static String firstScriptOf(String page) {
        List<String> scripts = scriptsOf(page);
        assertThat(scripts).as("/doc.html 里要有脚本文件的地址").isNotEmpty();
        return scripts.get(0);
    }
}
