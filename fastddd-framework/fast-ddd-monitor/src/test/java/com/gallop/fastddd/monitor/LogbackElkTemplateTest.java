package com.gallop.fastddd.monitor;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.Profiles;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ELK 模板（{@code logback-elk.xml}）的回归测试。
 *
 * <p>模板里的根 Logger 写在 {@code <springProfile>} 块里，Spring Boot 只激活匹配的块。没有哪一块定义根 Logger 时，
 * 整个应用一行日志都不输出。以前只写了 {@code dev}、{@code test}、{@code prod} 三个名字，不激活 profile
 * 或者用别的名字时就落空了。
 *
 * @author gallop
 * @since 2026-12-11
 */
class LogbackElkTemplateTest {

    /** 逐个检查的 profile 组合。第一组是不激活任何 profile，Spring Boot 这时按 {@code default} 算。 */
    private static final List<List<String>> PROFILE_SELECTIONS = List.of(
            List.of("default"), List.of("dev"), List.of("test"), List.of("prod"),
            List.of("uat"), List.of("dev", "prod"), List.of("dev", "uat"));

    @Test
    void everyProfileSelectionGetsExactlyOneRootLoggerWithAppenders() throws Exception {
        List<Element> blocks = profileBlocksWithARootLogger();
        assertThat(blocks).as("springProfile blocks that define the root logger").isNotEmpty();

        for (List<String> active : PROFILE_SELECTIONS) {
            List<Element> matching = new ArrayList<>();
            for (Element block : blocks) {
                if (Profiles.of(block.getAttribute("name")).matches(active::contains)) {
                    matching.add(block);
                }
            }
            assertThat(matching)
                    .as("blocks with a root logger for the active profiles %s", active)
                    .hasSize(1);
            assertThat(matching.get(0).getElementsByTagName("appender-ref").getLength())
                    .as("appenders of the root logger for the active profiles %s", active)
                    .isPositive();
        }
    }

    private static List<Element> profileBlocksWithARootLogger() throws Exception {
        List<Element> found = new ArrayList<>();
        try (InputStream template = LogbackElkTemplateTest.class.getResourceAsStream("/logback-elk.xml")) {
            assertThat(template).as("logback-elk.xml on the classpath").isNotNull();
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            Document document = factory.newDocumentBuilder().parse(template);
            NodeList profiles = document.getDocumentElement().getElementsByTagName("springProfile");
            for (int i = 0; i < profiles.getLength(); i++) {
                Element block = (Element) profiles.item(i);
                if (block.getElementsByTagName("root").getLength() > 0) {
                    found.add(block);
                }
            }
        }
        return found;
    }
}
